public class Main {
    public static void main(String[] args) {
        jade.Boot.main(new String[]{
                "-gui",
                "A:GraphNodeAgent(B,C);" +
                        "B:GraphNodeAgent(A,D);" +
                        "C:GraphNodeAgent(A,D);" +
                        "D:GraphNodeAgent(B,C,E);" +
                        "E:GraphNodeAgent(D)"
        });
    }
}
