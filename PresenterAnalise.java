import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class PresenterAnalise {
    private final AnalisadorLexico analisador;
    private final VisaoEditor editor;
    private final VisaoResultados resultados;

    public PresenterAnalise(AnalisadorLexico analisador, VisaoEditor editor, VisaoResultados resultados) {
        this.analisador = analisador; 
        this.editor = editor; 
        this.resultados = resultados;
    }

    public void iniciar(){ 
        editor.definirTexto(ProgramaExemplo.TEXTO); 
        analisar(""); 
    }

    public void aoTextoAlterado(){ 
        analisar(""); 
    }
    
    public void aoCompilar(){ 
        analisar(" — análise concluída");
    }

    public void aoCarregarExemplo(){ 
        editor.definirTexto(ProgramaExemplo.TEXTO); 
    }

    public void aoSelecionarMensagem(Mensagem mensagem){ 
        editor.selecionarTrecho(mensagem.getInicio(), mensagem.getFim());
    }

    private void analisar(String sufixoStatus) {
        ResultadoAnalise lexico = analisador.analisar(editor.obterTexto());
        ResultadoAnalise r = acrescentarSintaxe(lexico);
        editor.marcarProblemas(r.getMensagens());
        resultados.exibirMensagens(r.getMensagens());
        resultados.exibirTokens(r.getTokens());
        resultados.exibirSimbolos(r.getSimbolos());
        resultados.exibirStatus("  " + r.getTokens().size() + " tokens, " + r.contarErros() + " erro(s), "
            + r.contarAvisos() + " aviso(s)" + sufixoStatus);
    }

    // Roda o parser sobre os tokens do léxico e junta as mensagens, ordenadas por posição.
    // A tabela de símbolos traz primeiro os declarados pelo programa (com tipo e escopo)
    // e depois as palavras reservadas e operadores do léxico.
    // Se o parser falhar de forma inesperada, a análise léxica continua aparecendo.
    private ResultadoAnalise acrescentarSintaxe(ResultadoAnalise lexico) {
        List<Mensagem> todas = new ArrayList<>(lexico.getMensagens());
        List<Simbolo> simbolos = new ArrayList<>();
        try {
            AnalisadorSintatico sintatico = new AnalisadorSintatico(lexico.getTokens(), lexico.getMensagens());
            todas.addAll(sintatico.analisar());
            simbolos.addAll(sintatico.getSimbolos());          // declarados: com tipo e escopo
        } catch (Throwable falha) {
            falha.printStackTrace();
            return lexico;
        }
        for (Simbolo s : lexico.getSimbolos()) {               // palavras reservadas, operadores, pontuação
            if (s.getCategoria() != Categoria.IDENTIFICADOR) {
                simbolos.add(s);
            }
        }
        todas.sort(Comparator.comparingInt(Mensagem::getInicio));
        return new ResultadoAnalise(lexico.getTokens(), todas, simbolos);
    }
}
