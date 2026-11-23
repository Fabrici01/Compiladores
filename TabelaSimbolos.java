import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TabelaSimbolos{
    private Deque<Map<String, Simbolo>> pilhaEscopo = new ArrayDeque<>();
    private final Deque<String> nomesEscopo = new ArrayDeque<>();
    private final List<Simbolo> historico = new ArrayList<>();

    public TabelaSimbolos(){
        Map<String, Simbolo> escopoGlobal = new LinkedHashMap<>();
        this.pilhaEscopo.push(escopoGlobal);
        nomesEscopo.push("global");
    }

    public void abrirEscopo(String nome){
        pilhaEscopo.push(new LinkedHashMap<>());
        nomesEscopo.push(nome);
    }

    public Collection<Simbolo> fecharEscopo(){
        if(pilhaEscopo.size() > 1){
            nomesEscopo.pop();
            return pilhaEscopo.pop().values();
        }

        System.out.println("Impossível fechar o escopo Global!!!");
        return List.of();
    }

    public Collection<Simbolo> escopoAtual(){
        return this.pilhaEscopo.getFirst().values();
    }

    public List<Simbolo> getHistorico(){ return historico; }

    public boolean existeNoEscopoAtual(String nome){
        return this.pilhaEscopo.getFirst().containsKey(normaliza(nome));
    }

    public boolean inserir(Simbolo simbolo){
        if(!existeNoEscopoAtual(normaliza(simbolo.getNome()))){
            simbolo.setEscopo(nomesEscopo.peek());
            this.pilhaEscopo.getFirst().put(normaliza(simbolo.getNome()), simbolo);
            historico.add(simbolo);
            return true;
        }

        return false;
    }

    public boolean inserirNoGlobal(Simbolo simbolo){
        Map<String, Simbolo> escopoGlobal = this.pilhaEscopo.getLast();

        if(!escopoGlobal.containsKey(normaliza(simbolo.getNome()))){
            simbolo.setEscopo("global");
            escopoGlobal.put(normaliza(simbolo.getNome()), simbolo);
            historico.add(simbolo);
            return true;
        }

        return false;
    }

    public Simbolo buscar(String nome){
        for(Map<String, Simbolo> m : this.pilhaEscopo){
            if(m.containsKey(normaliza(nome))){
                return m.get(normaliza(nome));
            }
        }

        return null;
    }

    private String normaliza(String nome){
        return nome.toUpperCase();
    }
}
