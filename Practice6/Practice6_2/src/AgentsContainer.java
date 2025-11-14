public class AgentsContainer {
    public static void main(String[] args) {
        jade.Boot.main(new String[]{
                "-container",
                "A:GraphNodeAgent(B,C);" +
                        "B:GraphNodeAgent(A,D);" +
                        "C:GraphNodeAgent(A,D);" +
                        "D:GraphNodeAgent(B,C,E);" +
                        "E:GraphNodeAgent(D)"
        });
    }
}
