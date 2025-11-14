import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.CyclicBehaviour;
import jade.core.behaviours.OneShotBehaviour;
import jade.core.behaviours.ThreadedBehaviourFactory;
import jade.domain.DFService;
import jade.domain.FIPAAgentManagement.DFAgentDescription;
import jade.domain.FIPAAgentManagement.ServiceDescription;
import jade.domain.FIPAException;
import jade.lang.acl.ACLMessage;
import jade.lang.acl.MessageTemplate;
import jade.util.Logger;

import java.util.ArrayList;
import java.util.List;

public class CalculatorAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CalculatorAgent.class.getName());
    private final ThreadedBehaviourFactory tbf = new ThreadedBehaviourFactory();
    private final List<AID> workers = new ArrayList<>();
    private volatile boolean isCoordinator = false;

    @Override
    protected void setup() {
        logger.info("Калькулятор " + getLocalName() + " вышел на смену");

        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());

            ServiceDescription sd = new ServiceDescription();
            sd.setType("calculator");
            sd.setName("sum-calculator");

            dfd.addServices(sd);

            DFService.register(this, dfd);
            logger.info(getLocalName() + ": зарегистрировался в DF как calculator");
        } catch (FIPAException e) {
            logger.severe(getLocalName() + ": ошибка регистрации в DF: " + e.getMessage());
        }

        addBehaviour(new DFUpdateBehaviour(this, workers, 3000));
        addBehaviour(new LeaderElectionBehaviour(this, workers, 2000));
        addBehaviour(new WorkerBehaviour());
        addBehaviour(new KillSwitchBehaviour());
    }

    public synchronized void onElectedCoordinator() {
        if (isCoordinator) {
            return;
        }
        if (workers.isEmpty()) {
            return;
        }
        AID leader = null;
        for (AID w : workers) {
            if (leader == null || w.getLocalName().compareTo(leader.getLocalName()) < 0) {
                leader = w;
            }
        }
        if (leader == null || !leader.equals(getAID())) {
            return;
        }

        isCoordinator = true;

        logger.info(getLocalName() + ": избран координатором среди " + workers.size() + " вычислителей");

        try {
            DFService.deregister(this);
        } catch (FIPAException ignored) {
        }

        try {
            DFAgentDescription dfd = new DFAgentDescription();
            dfd.setName(getAID());

            ServiceDescription sdCalc = new ServiceDescription();
            sdCalc.setType("calculator");
            sdCalc.setName("sum-calculator");

            ServiceDescription sdCoord = new ServiceDescription();
            sdCoord.setType("coordinator");
            sdCoord.setName("sum-coordinator");

            dfd.addServices(sdCalc);
            dfd.addServices(sdCoord);

            DFService.register(this, dfd);
            logger.info(getLocalName() + ": зарегистрировался в DF как calculator и coordinator");
        } catch (FIPAException e) {
            logger.severe(getLocalName() + ": ошибка регистрации в DF как coordinator: " + e.getMessage());
        }

        addBehaviour(new CoordinatorBehaviour());
    }

    private class WorkerBehaviour extends CyclicBehaviour {
        private final MessageTemplate mt = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.and(
                        MessageTemplate.MatchLanguage("sum"),
                        MessageTemplate.MatchConversationId("sub-sum")
                )
        );

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(mt);
            if (msg == null) {
                block();
                return;
            }

            String content = msg.getContent();
            logger.info(getLocalName() + ": получил задачку " + content
                    + " от " + msg.getSender().getLocalName()
                    + ", запускаю вычисление в отдельном потоке");

            addBehaviour(tbf.wrap(new OneShotBehaviour(myAgent) {
                @Override
                public void action() {
                    try {
                        String[] parts = content.split(",");
                        int a = Integer.parseInt(parts[0].trim());
                        int b = Integer.parseInt(parts[1].trim());

                        long result = sumRange(a, b);

                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.CONFIRM);
                        reply.setLanguage("sum");
                        reply.setConversationId("sub-sum");
                        reply.setContent(String.valueOf(result));

                        myAgent.send(reply);
                        logger.info(getLocalName()
                                + ": вычисление завершено, результат " + result
                                + " отправлен " + msg.getSender().getLocalName());
                    } catch (Exception e) {
                        logger.warning(getLocalName()
                                + ": ошибка вычисления для задачки " + content);
                    }
                }
            }));
        }
    }

    private class CoordinatorBehaviour extends CyclicBehaviour {
        private final MessageTemplate mt = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.and(
                        MessageTemplate.MatchLanguage("sum"),
                        MessageTemplate.MatchConversationId("global-sum")
                )
        );

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(mt);
            if (msg == null) {
                block();
                return;
            }

            String content = msg.getContent();
            logger.info("Координатор " + getLocalName()
                    + ": получил глобальную задачу " + content
                    + " от " + msg.getSender().getLocalName());

            addBehaviour(new OneShotBehaviour() {
                @Override
                public void action() {
                    long total = 0L;
                    try {
                        String[] parts = content.split(",");
                        int a = Integer.parseInt(parts[0].trim());
                        int b = Integer.parseInt(parts[1].trim());
                        total = distributedSum(a, b);
                    } catch (Exception e) {
                        logger.severe("Координатор " + getLocalName()
                                + ": ошибка разбора диапазона " + content);
                    }

                    ACLMessage reply = msg.createReply();
                    reply.setPerformative(ACLMessage.CONFIRM);
                    reply.setLanguage("sum");
                    reply.setConversationId("global-sum");
                    reply.setContent(String.valueOf(total));

                    myAgent.send(reply);
                    logger.info("Координатор " + getLocalName()
                            + ": задача выполнена, общий результат = " + total
                            + ", отправлен заказчику " + msg.getSender().getLocalName());
                }
            });
        }
    }

    private class KillSwitchBehaviour extends CyclicBehaviour {
        private final MessageTemplate mt = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.REQUEST),
                MessageTemplate.and(
                        MessageTemplate.MatchLanguage("control"),
                        MessageTemplate.MatchConversationId("control")
                )
        );

        @Override
        public void action() {
            ACLMessage msg = myAgent.receive(mt);
            if (msg == null) {
                block();
                return;
            }

            String content = msg.getContent();
            if ("kill".equalsIgnoreCase(content) && isCoordinator) {
                logger.info("Координатор " + getLocalName()
                        + ": получил kill-switch от " + msg.getSender().getLocalName()
                        + ", дерегистрируюсь и завершаю работу");
                doDelete();
            } else {
                logger.info(getLocalName()
                        + ": получил control \"" + content + "\" от "
                        + msg.getSender().getLocalName() + ", игнорирую");
            }
        }
    }

    private long sumRange(int a, int b) {
        long s = 0L;
        for (int i = a; i <= b; i++) {
            s += i;
        }
        return s;
    }

    private long distributedSum(int a, int b) {
        if (workers.isEmpty()) {
            logger.warning("Координатор " + getLocalName()
                    + ": нет работников, возвращаю 0");
            return 0L;
        }

        List<AID> snapshot = new ArrayList<>(workers);
        int n = snapshot.size();
        int totalCount = b - a + 1;
        int base = totalCount / n;
        int remainder = totalCount % n;

        int currentStart = a;

        logger.info("Координатор " + getLocalName()
                + ": разбиваю [" + a + ";" + b + "] на " + n + " кусочков");

        long localSum = 0L;
        int pending = 0;

        for (int i = 0; i < n; i++) {
            int length = base + (i < remainder ? 1 : 0);
            int subA = currentStart;
            int subB = currentStart + length - 1;
            currentStart = subB + 1;

            AID worker = snapshot.get(i);

            if (worker.equals(getAID())) {
                long part = sumRange(subA, subB);
                localSum += part;
                logger.info("Координатор " + getLocalName()
                        + ": считаю локально [" + subA + ";" + subB + "] = " + part);
            } else {
                ACLMessage req = new ACLMessage(ACLMessage.REQUEST);
                req.setLanguage("sum");
                req.setConversationId("sub-sum");
                req.setContent(subA + "," + subB);
                req.addReceiver(worker);

                send(req);
                pending++;
                logger.info("Координатор " + getLocalName()
                        + ": отправил " + worker.getLocalName()
                        + " работу [" + subA + ";" + subB + "]");
            }
        }

        long total = localSum;

        if (pending == 0) {
            return total;
        }

        MessageTemplate mt = MessageTemplate.and(
                MessageTemplate.MatchPerformative(ACLMessage.CONFIRM),
                MessageTemplate.and(
                        MessageTemplate.MatchLanguage("sum"),
                        MessageTemplate.MatchConversationId("sub-sum")
                )
        );

        while (pending > 0) {
            ACLMessage msg = blockingReceive(mt);
            if (msg != null) {
                try {
                    long part = Long.parseLong(msg.getContent().trim());
                    total += part;
                    pending--;
                    logger.info("Координатор " + getLocalName()
                            + ": получил ответ от " + msg.getSender().getLocalName()
                            + " = " + part + ", осталось " + pending);
                } catch (Exception e) {
                    logger.warning("Координатор " + getLocalName()
                            + ": не удалось распарсить ответ " + msg.getContent());
                }
            }
        }

        return total;
    }

    @Override
    protected void takeDown() {
        try {
            DFService.deregister(this);
            logger.info(getLocalName() + ": снялся с регистрации в DF");
        } catch (FIPAException e) {
            logger.severe(getLocalName() + ": ошибка снятия регистрации в DF: " + e.getMessage());
        }
        tbf.interrupt();
    }
}
