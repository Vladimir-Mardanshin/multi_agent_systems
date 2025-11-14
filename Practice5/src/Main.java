public class Main {
    public static void main(String[] args) {
        jade.Boot.main(new String[]{
                "-gui",
                "coord1:CoordinatorAgent;" +
                        "coord2:CoordinatorAgent;" +
                        "worker1:CalculatorAgent;" +
                        "worker2:CalculatorAgent;" +
                        "worker3:CalculatorAgent;" +
                        "customer:CustomerAgent"
        });
    }
}
