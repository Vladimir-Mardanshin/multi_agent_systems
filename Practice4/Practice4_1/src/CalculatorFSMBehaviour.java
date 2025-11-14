import jade.core.Agent;
import jade.core.behaviours.Behaviour;
import jade.core.behaviours.FSMBehaviour;
import jade.lang.acl.ACLMessage;
import jade.util.Logger;

public class CalculatorFSMBehaviour extends FSMBehaviour {

    private static final String STATE_WAIT = "WAIT";
    private static final String STATE_COMPUTE = "COMPUTE";

    private final Logger logger = Logger.getMyLogger(CalculatorFSMBehaviour.class.getName());

    private ACLMessage currentTask;
    private int a;
    private int b;
    private int current;
    private int result;

    public CalculatorFSMBehaviour(Agent aAgent) {
        super(aAgent);

        Behaviour waitState = createWaitState();
        Behaviour computeState = createComputeState();

        registerFirstState(waitState, STATE_WAIT);
        registerState(computeState, STATE_COMPUTE);

        registerTransition(STATE_WAIT, STATE_COMPUTE, 1);

        registerDefaultTransition(STATE_COMPUTE, STATE_WAIT);
    }

    private Behaviour createWaitState() {
        return new Behaviour(myAgent) {

            private boolean received = false;

            @Override
            public void onStart() {
                received = false;
            }

            @Override
            public void action() {
                ACLMessage msg = myAgent.receive();
                if (msg == null) {
                    block();
                    return;
                }

                if (msg.getPerformative() == ACLMessage.REQUEST &&
                        "sum".equals(msg.getLanguage())) {

                    currentTask = msg;
                    String content = msg.getContent();

                    try {
                        String[] parts = content.split(",");
                        a = Integer.parseInt(parts[0].trim());
                        b = Integer.parseInt(parts[1].trim());
                        current = a;
                        result = 0;

                        logger.info(myAgent.getLocalName()
                                + ": получил задачку " + content
                                + ". Переход в состояние COMPUTE.");

                        received = true;
                    } catch (Exception e) {
                        logger.warning(myAgent.getLocalName()
                                + ": не смог распарсить задачку: " + content);
                        ACLMessage reply = msg.createReply();
                        reply.setPerformative(ACLMessage.DISCONFIRM);
                        reply.setLanguage("sum");
                        reply.setContent("Неверный формат диапазона");
                        myAgent.send(reply);
                    }
                } else {
                    logger.info(myAgent.getLocalName()
                            + ": сообщение не по теме в WAIT. Игнорирую.");
                }
            }

            @Override
            public boolean done() {
                return received;
            }

            @Override
            public int onEnd() {
                return received ? 1 : 0;
            }
        };
    }

    private Behaviour createComputeState() {
        return new Behaviour(myAgent) {

            private boolean finished = false;

            @Override
            public void onStart() {
                finished = false;
            }

            @Override
            public void action() {
                ACLMessage msg;
                while ((msg = myAgent.receive()) != null) {
                    if (msg.getPerformative() == ACLMessage.REQUEST &&
                            "sum".equals(msg.getLanguage())) {

                        ACLMessage refuse = msg.createReply();
                        refuse.setPerformative(ACLMessage.REFUSE);
                        refuse.setLanguage("sum");
                        refuse.setContent("Калькулятор " + myAgent.getLocalName() + " сейчас занят");
                        myAgent.send(refuse);

                        logger.info(myAgent.getLocalName()
                                + ": занят, отправил REFUSE для "
                                + msg.getSender().getLocalName());
                    } else {
                        logger.info(myAgent.getLocalName()
                                + ": во время вычисления получил что-то странное. Игнорирую.");
                    }
                }

                int stepsPerTick = 10_000;

                int count = 0;
                while (current <= b && count < stepsPerTick) {
                    result += current;
                    current++;
                    count++;
                }

                if (current > b) {
                    ACLMessage reply = currentTask.createReply();
                    reply.setPerformative(ACLMessage.CONFIRM);
                    reply.setLanguage("sum");
                    reply.setContent(String.valueOf(result));
                    myAgent.send(reply);

                    logger.info(myAgent.getLocalName()
                            + ": вычисление завершено. Результат = " + result
                            + ". Отправлен ответ координатору.");

                    finished = true;
                } else {
                    block(50);
                }
            }

            @Override
            public boolean done() {
                return finished;
            }

            @Override
            public int onEnd() {
                currentTask = null;
                a = b = current = result = 0;
                finished = false;
                return 0;
            }
        };
    }
}
