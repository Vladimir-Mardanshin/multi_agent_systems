import jade.core.AID;
import jade.core.Agent;
import jade.core.behaviours.OneShotBehaviour;
import jade.lang.acl.ACLMessage;
import jade.proto.ContractNetInitiator;
import jade.util.Logger;

import java.util.Date;
import java.util.Enumeration;
import java.util.Vector;

public class CustomerAgent extends Agent {

    private final Logger logger = Logger.getMyLogger(CustomerAgent.class.getName());

    @Override
    protected void setup() {
        logger.info("Заказчик " + getLocalName() + " запущен");

        addBehaviour(new OneShotBehaviour(this) {
            @Override
            public void action() {
                try {
                    Thread.sleep(4000);
                } catch (InterruptedException ignored) {
                }

                ACLMessage cfp = new ACLMessage(ACLMessage.CFP);
                cfp.setLanguage("sum");
                cfp.setContent("1,100000000");
                cfp.setConversationId("sum-contract");
                cfp.setReplyByDate(new Date(System.currentTimeMillis() + 10000));
                cfp.addReceiver(new AID("coord1", AID.ISLOCALNAME));
                cfp.addReceiver(new AID("coord2", AID.ISLOCALNAME));

                logger.info(getLocalName() + ": рассылаю CFP двум координаторам");

                addBehaviour(new ContractNetInitiator(myAgent, cfp) {

                    @Override
                    protected void handlePropose(ACLMessage propose, Vector acceptances) {
                        logger.info(getLocalName() + ": получил PROPOSE от "
                                + propose.getSender().getLocalName()
                                + " содержимое: " + propose.getContent());
                    }

                    @Override
                    protected void handleRefuse(ACLMessage refuse) {
                        logger.info(getLocalName() + ": получил REFUSE от "
                                + refuse.getSender().getLocalName()
                                + " текст: " + refuse.getContent());
                    }

                    @Override
                    @SuppressWarnings("rawtypes")
                    protected void handleAllResponses(Vector responses, Vector acceptances) {
                        int bestIndex = -1;
                        int i = 0;

                        Enumeration e = responses.elements();
                        while (e.hasMoreElements()) {
                            ACLMessage msg = (ACLMessage) e.nextElement();
                            ACLMessage reply = msg.createReply();
                            reply.setLanguage("sum");
                            acceptances.add(reply);

                            if (msg.getPerformative() == ACLMessage.PROPOSE && bestIndex == -1) {
                                bestIndex = i;
                            }
                            i++;
                        }

                        if (bestIndex == -1) {
                            logger.info(getLocalName() + ": ни один координатор не сделал PROPOSE, всем REJECT_PROPOSAL");
                            for (int j = 0; j < acceptances.size(); j++) {
                                ACLMessage acc = (ACLMessage) acceptances.get(j);
                                acc.setPerformative(ACLMessage.REJECT_PROPOSAL);
                            }
                            return;
                        }

                        for (int j = 0; j < acceptances.size(); j++) {
                            ACLMessage acc = (ACLMessage) acceptances.get(j);
                            ACLMessage orig = (ACLMessage) responses.get(j);
                            if (j == bestIndex) {
                                acc.setPerformative(ACLMessage.ACCEPT_PROPOSAL);
                                logger.info(getLocalName() + ": отправляю ACCEPT_PROPOSAL координатору "
                                        + orig.getSender().getLocalName());
                            } else {
                                acc.setPerformative(ACLMessage.REJECT_PROPOSAL);
                                logger.info(getLocalName() + ": отправляю REJECT_PROPOSAL координатору "
                                        + orig.getSender().getLocalName());
                            }
                        }
                    }

                    @Override
                    protected void handleInform(ACLMessage inform) {
                        logger.info(getLocalName() + ": получил INFORM от "
                                + inform.getSender().getLocalName()
                                + " результат = " + inform.getContent());
                    }

                    @Override
                    protected void handleFailure(ACLMessage failure) {
                        logger.warning(getLocalName() + ": FAILURE от "
                                + failure.getSender().getLocalName());
                    }
                });
            }
        });
    }
}
