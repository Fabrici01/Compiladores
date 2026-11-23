import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AnalisadorSintatico {
    private final List<Token> tokens;
    private final List<Mensagem> mensagensLexicas;
    private final List<Mensagem> erros = new ArrayList<>();
    private final List<Mensagem> avisos = new ArrayList<>();
    private int indice = 0;
    private boolean panico = false;
    private int profundidade = 0;
    private int lacos = 0;                    // quantos WHILE/REPEAT/FOR estão abertos
    private Simbolo subprogramaAtual = null;  // procedimento ou função em análise
    private boolean retornoAtribuido = false; // a função atual recebeu valor de retorno?
    private int errosSintaticos = 0;
    private static Set<String> INICIO_EXPRESSAO = Set.of("(", "+", "-", "ID", "LITERAL", "NUM");
    private static Set<String> INICIO_INSTRUCAO = Set.of("ID", "IF", "WHILE", "REPEAT", "FOR", "BREAK", "CONTINUE", "BEGIN");
    private static Set<String> OPERADORES_RELACIONAIS = Set.of("=", "<>", "<", "<=", ">", ">=");
    private static Set<String> SINCRONIZA = Set.of(";", ")", "]", ",", "THEN", "DO", "TO", "DOWNTO",
        "BEGIN", "END", "VAR", "CONST", "TYPE", "PROCEDURE", "FUNCTION", "IF", "WHILE", "FOR", "REPEAT", "UNTIL");
    private final TabelaSimbolos tabelaSimbolo = new TabelaSimbolos();

    public AnalisadorSintatico(List<Token> tokens, List<Mensagem> mensagensLexicas) {
        this.tokens = tokens;
        this.mensagensLexicas = mensagensLexicas;
    }

    private Token devolveTokenAtual(){
        if(indice >= tokens.size()){
            return tokens.get(tokens.size() - 1);
        }

        return tokens.get(indice);
    }

    private void avancaToken(){
        if (!verificarTipo("EOF")){
            indice++;
        }
    }

    private boolean pertence(Set<String> conjunto){
        return conjunto.contains(devolveTokenAtual().getTipo());
    }

    private void registrarErroSintatico(Token t, String texto) {
        errosSintaticos++;
        erros.add(new Mensagem(t.getInicio(), t.getFim(), t.getLinha(), t.getColuna(), Severidade.ERRO, texto, "Erro Sintático"));
    }

    private void registrarErroSemantico(Token t, String texto) {
        erros.add(new Mensagem(t.getInicio(), t.getFim(), t.getLinha(), t.getColuna(), Severidade.ERRO, texto, "Erro Semântico"));
    }

    private void registrarAviso(Token t, String texto) {
        avisos.add(new Mensagem(t.getInicio(), t.getFim(), t.getLinha(), t.getColuna(), Severidade.AVISO, texto, "Aviso"));
    }

    private boolean lacunaLexica() {
        int fimAnterior = 0;
        if (indice > 0) {
            fimAnterior = tokens.get(indice - 1).getFim();
        }
        int inicioAtual = devolveTokenAtual().getInicio();
        for (int i = 0; i < mensagensLexicas.size(); i++) {
            Mensagem m = mensagensLexicas.get(i);
            if (m.ehErro() && m.getInicio() >= fimAnterior && m.getInicio() < inicioAtual) {
                return true;
            }
        }
        return false;
    }

    private void reportarErro(String texto){
    if(panico){
        return;
    }
    panico = true;
    if(lacunaLexica()){
        return;
    }
    Token t = devolveTokenAtual();
    if(verificarTipo("EOF") && indice > 0){
        t = tokens.get(indice - 1);
    }
    registrarErroSintatico(t, texto);
}

    private void sincronizar(){
        if(panico){
            while(!pertence(SINCRONIZA) && !verificarTipo("EOF")){
                avancaToken();
            }
        }
    }

    private boolean verificarTipo(String tipo) {
        return devolveTokenAtual().getTipo().equals(tipo);
    }

    private boolean match(String tipo){
        if(verificarTipo(tipo)){
            panico = false;
            avancaToken();
            return true;
        } else {
            reportarErro("Esperado: " + tipo + ", encontrado: " + devolveTokenAtual().getTipo());
            return false;
        }
    }

    private boolean ehFim() {
        return verificarTipo("EOF");
    }

    private String descricaoAtual() {
        if (ehFim()) {
            return "fim do arquivo";
        }
        return "'" + devolveTokenAtual().getLexema() + "'";
    }

    private boolean entrar() {
        profundidade++;
        if (profundidade > 200) {
            reportarErro("construção aninhada demais para ser analisada");
            sincronizar();
            return false;
        }
        return true;
    }

    private void inserirSimbolo(Token t, Categoria categoria, Tipo tipo){
        Simbolo simbolo = new Simbolo(t.getLexema(), categoria, tipo, t.getLinha());
        simbolo.setDeclaracao(t);
        if(!tabelaSimbolo.inserir(simbolo)){
            registrarErroSemantico(t, "'" + t.getLexema() + "' já declarado");
        }
    }

    private void verificarAtribuicao(Token ref, Tipo destino, Tipo origem){
        if(!RegrasTipo.atribuivel(destino, origem)){
            registrarErroSemantico(ref, "tipos incompatíveis: esperado " + destino + ", encontrado " + origem);
        }
    }

    private void exigirInteiro(Token ref, Tipo t, String texto){
        if(t != Tipo.ERRO && t != Tipo.INTEGER){
            registrarErroSemantico(ref, texto + " deve ser INTEGER, encontrado " + t);
        }
    }

    private Tipo aplicarAritmetico(Token op, Tipo a, Tipo b){
        Tipo r = RegrasTipo.aritmetico(op.getLexema(), a, b);
        if(r == null){
            registrarErroSemantico(op, "operador '" + op.getLexema() + "' não se aplica a " + a + " e " + b);
            return Tipo.ERRO;
        }
        return r;
    }

    // tipo do campo "campo" de um valor de tipo "base"
    private Tipo campoDe(Tipo base, Token campo){
        if(base == Tipo.ERRO){
            return Tipo.ERRO;
        }
        if(!base.ehRegistro()){
            registrarErroSemantico(campo, "valor do tipo " + base + " não possui campos");
            return Tipo.ERRO;
        }
        Tipo t = base.campo(campo.getLexema());
        if(t == null){
            registrarErroSemantico(campo, "o registro '" + base + "' não tem o campo '" + campo.getLexema() + "'");
            return Tipo.ERRO;
        }
        return t;
    }

    // chamada f(args): devolve o tipo de retorno (VAZIO para procedimento)
    private Tipo chamada(Token id, Simbolo s){
        avancaToken();                          // consome '('
        List<Tipo> argumentos = parametros2();
        match(")");
        if(s == null){
            return Tipo.ERRO;                   // 'não declarado' já foi reportado por quem chamou
        }
        if(s.getCategoria() != Categoria.PROCEDIMENTO && s.getCategoria() != Categoria.FUNCAO){
            registrarErroSemantico(id, "'" + id.getLexema() + "' é " + s.getCategoria() + " e não pode ser chamado");
            return Tipo.ERRO;
        }
        List<Tipo> esperados = s.getParametros();
        if(esperados.size() != argumentos.size()){
            registrarErroSemantico(id, "'" + id.getLexema() + "' espera " + esperados.size()
                + " argumento(s), recebeu " + argumentos.size());
        }else{
            for(int i = 0; i < esperados.size(); i++){
                if(!RegrasTipo.atribuivel(esperados.get(i), argumentos.get(i))){
                    registrarErroSemantico(id, "argumento " + (i + 1) + " de '" + id.getLexema()
                        + "': esperado " + esperados.get(i) + ", encontrado " + argumentos.get(i));
                }
            }
        }
        return s.getCategoria() == Categoria.FUNCAO ? s.getTipo() : Tipo.VAZIO;
    }

    private void condicao(Token palavra){
        Tipo t = expr();
        if(t != Tipo.ERRO && t != Tipo.BOOLEAN){
            registrarErroSemantico(palavra, "condição deve ser BOOLEAN, encontrado " + t);
        }
    }

    // fator -> '(' expr ')' | ID varResto | ID '(' parametros2 ')' | NUM | LITERAL
    private Tipo fator() {
        if (verificarTipo("(")) {
            avancaToken();
            Tipo tipoExpr = expr();
            match(")");

            return tipoExpr;
        } else if (verificarTipo("ID")) {
            Token id = devolveTokenAtual();
            avancaToken();

            Simbolo simbolo = tabelaSimbolo.buscar(id.getLexema());

            if(simbolo == null){
                registrarErroSemantico(id, "'" + id.getLexema() + "' não declarado");
                if(verificarTipo("(")){
                    chamada(id, null);          // consome a chamada para não gerar erro sintático
                    return Tipo.ERRO;
                }
                return varResto(Tipo.ERRO);
            }

            simbolo.marcarUsado();

            if(verificarTipo("(")){             // chamada de função dentro de expressão
                Tipo r = chamada(id, simbolo);
                if(simbolo.getCategoria() == Categoria.PROCEDIMENTO){
                    registrarErroSemantico(id, "procedimento '" + id.getLexema() + "' não devolve valor");
                    return Tipo.ERRO;
                }
                return r;
            }

            Categoria c = simbolo.getCategoria();
            if(c != Categoria.VARIAVEL && c != Categoria.PARAMETRO && c != Categoria.CONSTANTE){
                registrarErroSemantico(id, "'" + id.getLexema() + "' é " + c + " e não pode ser usado como valor");
                return varResto(Tipo.ERRO);
            }

            return varResto(simbolo.getTipo());
        } else if (verificarTipo("NUM")) {
            Token num = devolveTokenAtual();
            avancaToken();

            if (num.getLexema().contains(".")) {
                return Tipo.REAL;
            }

            return Tipo.INTEGER;

            } else if (verificarTipo("LITERAL")) {
                Token literal = devolveTokenAtual();
                avancaToken();

                if (literal.getAtributo().length() == 1){
                    return Tipo.CHAR;
                }

                return Tipo.STRING;
        } else {
            reportarErro("esperado uma expressão, encontrado " + descricaoAtual());
            sincronizar();
        }

        return Tipo.ERRO;
    }

    // varResto -> '[' exprOp ']' | '.' ID | vazio
    private Tipo varResto(Tipo base) {
        if (verificarTipo("[")) {
            Token abre = devolveTokenAtual();
            avancaToken();
            Tipo indice = exprOp();
            match("]");
            exigirInteiro(abre, indice, "índice");

            if (base == Tipo.ERRO){
                return Tipo.ERRO;
            }

            if (base == Tipo.STRING){
                return Tipo.CHAR;
            }

            registrarErroSemantico(abre, "valor do tipo " + base + " não pode ser indexado");
            return Tipo.ERRO;

        }else if (verificarTipo(".")) {
            avancaToken();
            Token campo = devolveTokenAtual();
            if(!match("ID")){
                return Tipo.ERRO;
            }
            return campoDe(base, campo);
        }

        return base;
    }

    // unario -> ('+' | '-')? fator
    private Tipo unario() {
        Token sinal = null;
        if (verificarTipo("+") || verificarTipo("-")) {
            sinal = devolveTokenAtual();
            avancaToken();
        }
        Tipo t = fator();
        if (sinal != null && t != Tipo.ERRO && !t.ehNumerico()) {
            registrarErroSemantico(sinal, "sinal '" + sinal.getLexema() + "' exige INTEGER ou REAL, encontrado " + t);
            return Tipo.ERRO;
        }
        return t;
    }

    // termo -> unario (('*' | '/') unario)*
    private Tipo termo() {
        Tipo tipoTermo = unario();
        while (verificarTipo("*") || verificarTipo("/")) {
            Token op = devolveTokenAtual();
            avancaToken();
            Tipo direito = unario();
            tipoTermo = aplicarAritmetico(op, tipoTermo, direito);
        }

        return tipoTermo;
    }

    // exprOp -> termo (('+' | '-') termo)*
    private Tipo exprOp() {
        Tipo tipoExprOp = termo();
        while (verificarTipo("+") || verificarTipo("-")) {
            Token op = devolveTokenAtual();
            avancaToken();
            Tipo direito = termo();
            tipoExprOp = aplicarAritmetico(op, tipoExprOp, direito);
        }

        return tipoExprOp;
    }

    // exprComp -> exprOp (operadorRelacional exprOp)*   : o resultado é sempre BOOLEAN
    private Tipo exprComp() {
        Tipo tipoComp = exprOp();
        while (pertence(OPERADORES_RELACIONAIS)) {
            Token op = devolveTokenAtual();
            avancaToken();
            Tipo direito = exprOp();
            if (!RegrasTipo.comparavel(tipoComp, direito)) {
                registrarErroSemantico(op, "não é possível comparar " + tipoComp + " com " + direito);
            }
            tipoComp = Tipo.BOOLEAN;
        }

        return tipoComp;
    }

    // expr -> exprComp (('OU' | 'E') exprComp)*
    private Tipo expr() {
        if (!entrar()) {
            profundidade--;
            return Tipo.ERRO;
        }
        Tipo tipoExpr = exprComp();
        while (verificarTipo("OU") || verificarTipo("E")) {
            Token op = devolveTokenAtual();
            avancaToken();
            Tipo direito = exprComp();
            boolean esqOk = tipoExpr == Tipo.ERRO || tipoExpr == Tipo.BOOLEAN;
            boolean dirOk = direito == Tipo.ERRO || direito == Tipo.BOOLEAN;
            if (!esqOk || !dirOk) {
                registrarErroSemantico(op, "operador '" + op.getLexema().toUpperCase() + "' exige operandos BOOLEAN");
            }
            tipoExpr = Tipo.BOOLEAN;
        }
        profundidade--;
        return tipoExpr;
    }

    // bloco -> 'BEGIN' instrucoes 'END' ';'
    private void bloco() {
        match("BEGIN");
        instrucoes();
        match("END");
        match(";");
    }

    // instrucoes -> (inst)*   (para em END, UNTIL ou fim do arquivo)
    private void instrucoes() {
        boolean descartou = false;
        while (!ehFim() && !verificarTipo("END") && !verificarTipo("UNTIL")) {
            if (pertence(INICIO_INSTRUCAO)) {
                if (descartou) {
                    panico = false;      // depois de descartar lixo, o próximo erro real deve aparecer
                    descartou = false;
                }
                int antes = indice;
                inst();
                if (indice == antes) {
                    avancaToken();       // trava de segurança: toda volta precisa consumir token
                }
            } else {
                reportarErro("token inesperado " + descricaoAtual());
                avancaToken();
                descartou = true;
            }
        }
    }

    // inst: controla a profundidade e delega ao corpo
    private void inst() {
        if (!entrar()) {
            profundidade--;
            return;
        }
        instCorpo();
        profundidade--;
    }

    private void instCorpo() {
        if (verificarTipo("ID")) {
            Token id = devolveTokenAtual();
            avancaToken();
            instResto(id);
        } else if (verificarTipo("IF")) {
            Token palavra = devolveTokenAtual();
            avancaToken();
            condicao(palavra);
            match("THEN");
            inst();
            if (verificarTipo("ELSE")) {   // ELSE pertence ao IF mais próximo
                avancaToken();
                inst();
            }
        } else if (verificarTipo("WHILE")) {
            Token palavra = devolveTokenAtual();
            avancaToken();
            condicao(palavra);
            match("DO");
            lacos++;
            inst();
            lacos--;
        } else if (verificarTipo("REPEAT")) {
            Token palavra = devolveTokenAtual();
            avancaToken();
            lacos++;
            instrucoes();
            lacos--;
            match("UNTIL");
            condicao(palavra);
            match(";");
        } else if (verificarTipo("FOR")) {
            Token palavra = devolveTokenAtual();
            avancaToken();
            Token controle = devolveTokenAtual();
            if (match("ID")) {
                Simbolo s = tabelaSimbolo.buscar(controle.getLexema());
                if (s == null) {
                    registrarErroSemantico(controle, "'" + controle.getLexema() + "' não declarado");
                } else {
                    s.marcarUsado();
                    boolean variavel = s.getCategoria() == Categoria.VARIAVEL || s.getCategoria() == Categoria.PARAMETRO;
                    if (!variavel) {
                        registrarErroSemantico(controle, "'" + controle.getLexema() + "' não é uma variável");
                    } else {
                        exigirInteiro(controle, s.getTipo(), "variável do FOR");
                    }
                }
            }
            match(":=");
            exigirInteiro(palavra, expr(), "valor inicial do FOR");
            if (verificarTipo("TO") || verificarTipo("DOWNTO")) {
                avancaToken();
            } else {
                reportarErro("esperado 'TO' ou 'DOWNTO', encontrado " + descricaoAtual());
            }
            exigirInteiro(palavra, expr(), "limite do FOR");
            match("DO");
            lacos++;
            inst();
            lacos--;
        } else if (verificarTipo("BREAK") || verificarTipo("CONTINUE")) {
            Token palavra = devolveTokenAtual();
            avancaToken();
            if (lacos == 0) {
                registrarErroSemantico(palavra, "'" + palavra.getLexema().toUpperCase() + "' fora de um laço");
            }
            match(";");
        } else if (verificarTipo("BEGIN")) {
            bloco();
        } else {
            reportarErro("esperado uma instrução, encontrado " + descricaoAtual());
        }
    }

    // tipoDestino: o que pode aparecer à esquerda de ':='
    private Tipo tipoDestino(Token id, Simbolo s){
        if(s == null){
            return Tipo.ERRO;
        }
        switch(s.getCategoria()){
            case VARIAVEL:
            case PARAMETRO:
                return s.getTipo();
            case CONSTANTE:
                registrarErroSemantico(id, "'" + id.getLexema() + "' é constante e não recebe atribuição");
                return Tipo.ERRO;
            case FUNCAO:
                if(s == subprogramaAtual){
                    retornoAtribuido = true;
                    return s.getTipo();
                }
                registrarErroSemantico(id, "só é possível atribuir ao nome da função '" + id.getLexema() + "' dentro dela");
                return Tipo.ERRO;
            default:
                registrarErroSemantico(id, "'" + id.getLexema() + "' é " + s.getCategoria() + " e não recebe atribuição");
                return Tipo.ERRO;
        }
    }

    // instResto: o que vem depois de "ID" no começo de uma instrução
    private void instResto(Token id) {
        Simbolo s = tabelaSimbolo.buscar(id.getLexema());
        if (s == null) {
            registrarErroSemantico(id, "'" + id.getLexema() + "' não declarado");
        } else {
            s.marcarUsado();
        }

        if (verificarTipo(":=")) {               // x := expr ;
            avancaToken();
            Tipo destino = tipoDestino(id, s);
            verificarAtribuicao(id, destino, expr());
            match(";");
        } else if (verificarTipo("[")) {         // v[i] := expr ;
            Token abre = devolveTokenAtual();
            avancaToken();
            Tipo indice = expr();
            match("]");
            match(":=");
            exigirInteiro(abre, indice, "índice");
            Tipo destino = tipoDestino(id, s);
            if (destino == Tipo.STRING) {
                destino = Tipo.CHAR;
            } else if (destino != Tipo.ERRO) {
                registrarErroSemantico(abre, "valor do tipo " + destino + " não pode ser indexado");
                destino = Tipo.ERRO;
            }
            verificarAtribuicao(id, destino, expr());
            match(";");
        } else if (verificarTipo(".")) {         // r.campo := expr ;
            avancaToken();
            Token campo = devolveTokenAtual();
            boolean temCampo = match("ID");
            match(":=");
            Tipo base = tipoDestino(id, s);
            Tipo destino = temCampo ? campoDe(base, campo) : Tipo.ERRO;
            verificarAtribuicao(id, destino, expr());
            match(";");
        } else if (verificarTipo("(")) {         // f(a, b) ;
            chamada(id, s);
            match(";");
        } else if (verificarTipo(";")) {         // só o identificador: não tem efeito
            avancaToken();
            registrarAviso(id, "Instrução com somente o identificador '" + id.getLexema() + "' não tem efeito");
        } else {
            reportarErro("esperado ':=', '[', '.', '(' ou ';', encontrado " + descricaoAtual());
            sincronizar();
        }
    }

    // parametros2 -> (expr (',' expr)*)?   argumentos de uma chamada
    private List<Tipo> parametros2() {
        List<Tipo> tipos = new ArrayList<>();
        if (pertence(INICIO_EXPRESSAO)) {
            tipos.add(expr());
            while (verificarTipo(",")) {
                avancaToken();
                tipos.add(expr());
            }
        }
        return tipos;
    }

    private Tipo tipo(){
        if(verificarTipo("INTEGER")){
            panico = false;
            avancaToken();

            return Tipo.INTEGER;
        }else if(verificarTipo("REAL")){
            panico = false;
            avancaToken();

            return Tipo.REAL;
        }else if(verificarTipo("CHAR")){
            panico = false;
            avancaToken();

            return Tipo.CHAR;
        }else if(verificarTipo("STRING") ){
            panico = false;
            avancaToken();

            return Tipo.STRING;
        }else if(verificarTipo("ID")){
            Token nome = devolveTokenAtual();
            panico = false;
            avancaToken();

            Simbolo s = tabelaSimbolo.buscar(nome.getLexema());
            if(s == null || s.getCategoria() != Categoria.TIPO){
                registrarErroSemantico(nome, "tipo '" + nome.getLexema() + "' não declarado");
                return Tipo.ERRO;
            }
            s.marcarUsado();
            return s.getTipo();
        }

        reportarErro("esperado um tipo (INTEGER, REAL, CHAR, STRING ou ID), encontrado " + descricaoAtual());
        sincronizar();
        return Tipo.ERRO;
    }

    private List<Token> conjuntoIds(){
        List<Token> nomes = new ArrayList<>();

        while(verificarTipo(",")){
            match(",");
            Token tokenAtual = devolveTokenAtual();
            if(match("ID")){
                nomes.add(tokenAtual);
            }
        }

        return nomes;
    }

    // campos != null: declara campos de um registro; senão insere símbolos de categoria
    private List<Tipo> declVar(Categoria categoria, Map<String, Tipo> campos){
        List<Token> nomes = new ArrayList<>();
        Token tokenAtual = devolveTokenAtual();

        if(match("ID")){
            nomes.add(tokenAtual);
        }

        nomes.addAll(conjuntoIds());
        match(":");
        Tipo tipoAtual = tipo();
        List<Tipo> tipos = new ArrayList<>();

        for(Token t : nomes){
            tipos.add(tipoAtual);
            if(campos != null){
                if(campos.putIfAbsent(t.getLexema().toUpperCase(), tipoAtual) != null){
                    registrarErroSemantico(t, "campo '" + t.getLexema() + "' já declarado");
                }
            }else{
                inserirSimbolo(t, categoria, tipoAtual);
            }
        }

        match(";");
        return tipos;
    }

    private List<Tipo> declVarList(Categoria categoria, Map<String, Tipo> campos){
        List<Tipo> tipos = new ArrayList<>();
        while(verificarTipo("ID")){
            tipos.addAll(declVar(categoria, campos));
        }
        return tipos;
    }

    private void declaracaoVariavel(){
        if(verificarTipo("VAR")){
            match("VAR");
            declVarList(Categoria.VARIAVEL, null);
        }
    }

    private Tipo corpoTipo(Token nome){
        if(verificarTipo("(")){
            match("(");
            List<Token> itens = new ArrayList<>();
            Token primeiro = devolveTokenAtual();
            if(match("ID")){
                itens.add(primeiro);
            }
            itens.addAll(conjuntoIds());
            match(")");

            List<String> nomes = new ArrayList<>();
            for(Token t : itens){
                nomes.add(t.getLexema());
            }
            Tipo tipoEnum = Tipo.enumeracao(nome.getLexema(), nomes);
            for(Token t : itens){
                inserirSimbolo(t, Categoria.CONSTANTE, tipoEnum);
            }
            return tipoEnum;
        }else if(verificarTipo("RECORD")){
            match("RECORD");
            Map<String, Tipo> campos = new LinkedHashMap<>();
            declVarList(null, campos);
            match("END");
            return Tipo.registro(nome.getLexema(), campos);
        }else{
            reportarErro("esperado '(' ou RECORD, encontrado " + descricaoAtual());
            sincronizar();
            return Tipo.ERRO;
        }
    }

    private void declTipoList(){
        while(verificarTipo("ID")){
            Token nome = devolveTokenAtual();
            match("ID");
            match("=");
            Tipo novo = corpoTipo(nome);
            match(";");
            if(novo != Tipo.ERRO){
                inserirSimbolo(nome, Categoria.TIPO, novo);
            }
        }
    }

    private void declaracaoTipos(){
        if(verificarTipo("TYPE")){
            match("TYPE");
            declTipoList();
        }
    }

    private void declConsResto(Token nome){
        Tipo declarado = null;
        Tipo doValor;

        if(verificarTipo(":")){
            match(":");
            declarado = tipo();
            match("=");
            doValor = valor();
            match(";");
        }else if(verificarTipo("=")){
            match("=");
            doValor = valor();
            match(";");
        }else{
            reportarErro("Esperava : ou = e encontrou " + descricaoAtual());
            sincronizar();
            return;
        }

        Tipo tipoFinal = doValor;
        if(declarado != null){
            verificarAtribuicao(nome, declarado, doValor);
            tipoFinal = declarado;
        }
        inserirSimbolo(nome, Categoria.CONSTANTE, tipoFinal);
    }

    private void declConsList(){
        while(verificarTipo("ID")){
            Token nome = devolveTokenAtual();
            match("ID");
            declConsResto(nome);
        }
    }

    private void declaracaoConsts(){
        if(verificarTipo("CONST")){
            match("CONST");
            declConsList();
        }
    }

    private Tipo valor(){
        return unario();
    }

    private List<Tipo> parametros(){
        return declVarList(Categoria.PARAMETRO, null);
    }

    private void declProc(){
        if(verificarTipo("PROCEDURE")){
            match("PROCEDURE");
            Token tokenNome = devolveTokenAtual();
            boolean temNome = match("ID");
            tabelaSimbolo.abrirEscopo(tokenNome.getLexema());
            match("(");
            List<Tipo> tiposParametros = parametros();
            match(")");
            match(";");

            Simbolo simbolo = new Simbolo(tokenNome.getLexema(), Categoria.PROCEDIMENTO, Tipo.VAZIO, tokenNome.getLinha());
            simbolo.setParametros(tiposParametros);
            simbolo.setDeclaracao(tokenNome);
            if(temNome && !tabelaSimbolo.inserirNoGlobal(simbolo)){
                registrarErroSemantico(tokenNome, "'" + tokenNome.getLexema() + "' já declarado");
            }
            subprogramaAtual = simbolo;

            declaracaoVariavel();
            bloco();

            subprogramaAtual = null;
            avisarNaoUsados(tabelaSimbolo.fecharEscopo());
        }else if(verificarTipo("FUNCTION")){
            match("FUNCTION");
            Token tokenNome = devolveTokenAtual();
            boolean temNome = match("ID");
            tabelaSimbolo.abrirEscopo(tokenNome.getLexema());
            match("(");
            List<Tipo> tiposParametros = parametros();
            match(")");
            match(":");
            Tipo tipoFuncao = tipo();
            match(";");

            Simbolo simbolo = new Simbolo(tokenNome.getLexema(), Categoria.FUNCAO, tipoFuncao, tokenNome.getLinha());
            simbolo.setParametros(tiposParametros);
            simbolo.setDeclaracao(tokenNome);
            if(temNome && !tabelaSimbolo.inserirNoGlobal(simbolo)){
                registrarErroSemantico(tokenNome, "'" + tokenNome.getLexema() + "' já declarado");
            }
            subprogramaAtual = simbolo;
            retornoAtribuido = false;

            declaracaoVariavel();
            bloco();

            if(temNome && !retornoAtribuido){
                registrarAviso(tokenNome, "função '" + tokenNome.getLexema() + "' nunca recebe valor de retorno");
            }
            subprogramaAtual = null;
            avisarNaoUsados(tabelaSimbolo.fecharEscopo());
        }else{
            reportarErro("Esperado PROCEDURE ou FUNCTION, encontrado " + descricaoAtual());
            sincronizar();
        }
    }

    private void declProcs(){
        while(verificarTipo("PROCEDURE") || verificarTipo("FUNCTION")){
            declProc();
        }
    }

    private void declaracoes(){
        declaracaoTipos();
        declaracaoVariavel();
        declaracaoConsts();
        declProcs();
    }

    private void programa(){
        match("PROGRAM");
        match("ID");
        match(";");
        declaracoes();
        match("BEGIN");
        instrucoes();
        match("END");
        match(".");
        avisarNaoUsados(tabelaSimbolo.escopoAtual());
        // Exigência extra: nada pode sobrar depois do '.'
        if (!ehFim()) {
            reportarErro("texto inesperado depois do fim do programa");
        }
    }

    private void avisarNaoUsados(Collection<Simbolo> escopo){
        if(errosSintaticos > 0){
            return;
        }
        for(Simbolo s : escopo){
            if(s.getCategoria() == Categoria.VARIAVEL && !s.foiUsado() && s.getDeclaracao() != null){
                registrarAviso(s.getDeclaracao(), "variável '" + s.getNome() + "' declarada e nunca usada");
            }
        }
    }

    public List<Simbolo> getSimbolos() {
        return tabelaSimbolo.getHistorico();
    }

    public List<Mensagem> analisar() {
        if (tokens.isEmpty()) {
            return new ArrayList<>();
        }
        programa();
        List<Mensagem> todas = new ArrayList<>(erros);
        todas.addAll(avisos);
        return todas;
    }
}
