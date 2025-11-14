import jade.core.Profile;
import jade.core.ProfileImpl;
import jade.core.Runtime;
import jade.wrapper.AgentContainer;
import jade.wrapper.AgentController;
import jade.wrapper.StaleProxyException;

public class AgentsContainer {

    public static void main(String[] args) {
        String host = "localhost";
        int port = 1099;

        Runtime rt = Runtime.instance();

        Profile profile = new ProfileImpl(host, port, null, false);
        AgentContainer container = rt.createAgentContainer(profile);

        try {
            AgentController coord1 = container.createNewAgent(
                    "coord1",
                    CoordinatorAgent.class.getName(),
                    null
            );
            AgentController coord2 = container.createNewAgent(
                    "coord2",
                    CoordinatorAgent.class.getName(),
                    null
            );
            AgentController worker1 = container.createNewAgent(
                    "worker1",
                    CalculatorAgent.class.getName(),
                    null
            );
            AgentController worker2 = container.createNewAgent(
                    "worker2",
                    CalculatorAgent.class.getName(),
                    null
            );
            AgentController worker3 = container.createNewAgent(
                    "worker3",
                    CalculatorAgent.class.getName(),
                    null
            );
            AgentController customer = container.createNewAgent(
                    "customer",
                    CustomerAgent.class.getName(),
                    null
            );

            coord1.start();
            coord2.start();
            worker1.start();
            worker2.start();
            worker3.start();
            customer.start();

        } catch (StaleProxyException e) {
            e.printStackTrace();
        }
    }
}
