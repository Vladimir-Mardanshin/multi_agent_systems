public class Main {
    public static void main(String[] args) {
        jade.Boot.main(new String[]{
                "-gui",
                "coord:CoordinatorAgent;" +
                        "worker1:CalculatorAgent;" +
                        "worker2:CalculatorAgent;" +
                        "worker3:CalculatorAgent"
        });
    }
}
