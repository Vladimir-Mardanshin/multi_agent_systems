import jade.core.Agent;

public class MyAgent extends Agent {

    @Override
    protected void setup() {
        System.out.println("Запускается агент: " + getLocalName());
        addBehaviour(new ReceiveBehaviour(this));
    }

}