public final class RegrasTipo {
    private RegrasTipo(){}

    // regra 1: atribuicao e passagem de argumento
    public static boolean atribuivel(Tipo destino, Tipo origem){
        if (destino == Tipo.ERRO || origem == Tipo.ERRO) return true;
        if (destino == origem) return true;
        if (destino == Tipo.REAL && origem == Tipo.INTEGER) return true;
        if (destino == Tipo.STRING && origem == Tipo.CHAR) return true;
        return false;
    }

    // regras 2, 3 e 4: devolve null se o operador nao se aplica
    public static Tipo aritmetico(String op, Tipo a, Tipo b){
        if (a == Tipo.ERRO || b == Tipo.ERRO) return Tipo.ERRO;
        if (op.equals("+") && a.ehTexto() && b.ehTexto()) return Tipo.STRING;
        if (!a.ehNumerico() || !b.ehNumerico()) return null;
        if (op.equals("/")) return Tipo.REAL;
        return (a == Tipo.INTEGER && b == Tipo.INTEGER) ? Tipo.INTEGER : Tipo.REAL;
    }

    // regra 5
    public static boolean comparavel(Tipo a, Tipo b){
        if (a == Tipo.ERRO || b == Tipo.ERRO) return true;
        if (a.ehNumerico() && b.ehNumerico()) return true;
        if (a.ehTexto() && b.ehTexto()) return true;
        return a == b && a != Tipo.VAZIO;   // BOOLEAN com BOOLEAN, mesma enumeracao
    }
}
