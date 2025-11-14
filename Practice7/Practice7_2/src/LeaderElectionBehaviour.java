import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.TickerBehaviour;

import java.util.List;

public class LeaderElectionBehaviour extends TickerBehaviour {

    private final List<AID> workers;

    public LeaderElectionBehaviour(Agent a, List<AID> workers, long period) {
        super(a, period);
        this.workers = workers;
    }

    @Override
    protected void onTick() {
        if (workers.isEmpty()) {
            return;
        }

        AID leader = null;
        for (AID w : workers) {
            if (leader == null || w.getLocalName().compareTo(leader.getLocalName()) < 0) {
                leader = w;
            }
        }

        if (leader != null && leader.equals(myAgent.getAID())) {
            if (myAgent instanceof CalculatorAgent) {
                ((CalculatorAgent) myAgent).onElectedCoordinator();
            }
        }
    }
}
