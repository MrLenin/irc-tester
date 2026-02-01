package alphaben.irc;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ActivitySimulator {

    private static final int ACTION_MESSAGE    = 0;
    private static final int ACTION_CTCP       = 1;
    private static final int ACTION_JOIN       = 2;
    private static final int ACTION_PART       = 3;
    private static final int ACTION_TOPIC      = 4;
    private static final int ACTION_NICK       = 5;
    private static final int ACTION_AWAY       = 6;
    private static final int ACTION_NOTICE     = 7;
    private static final int ACTION_PRIVMSG    = 8;
    private static final int ACTION_DISCONNECT = 9;

    private ScheduledExecutorService executor;
    private final List<ScheduledFuture<?>> futures = new ArrayList<>();
    private final Random random = new Random();
    private boolean running = false;

    public void start() {
        if (running || !ActivityConfig.activityEnabled) return;

        int clientCount = ClientPanel.clinets.size();
        if (clientCount == 0) return;

        executor = Executors.newScheduledThreadPool(
            Math.min(clientCount, Runtime.getRuntime().availableProcessors()),
            r -> {
                Thread t = new Thread(r, "ActivitySim");
                t.setDaemon(true);
                return t;
            }
        );

        running = true;

        long staggerStep = ActivityConfig.minInterval / Math.max(clientCount, 1);

        for (int i = 0; i < ClientPanel.clinets.size(); i++) {
            ClientPanel panel = ClientPanel.clinets.get(i);
            IrcClient client = panel.client;
            long initialDelay = staggerStep * i;
            scheduleNext(client, initialDelay);
        }
    }

    public void stop() {
        running = false;
        futures.forEach(f -> f.cancel(false));
        futures.clear();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    public boolean isRunning() {
        return running;
    }

    private void scheduleNext(IrcClient client, long delayMs) {
        if (!running || executor == null || executor.isShutdown()) return;

        ScheduledFuture<?> future = executor.schedule(
            () -> executeAction(client),
            delayMs,
            TimeUnit.MILLISECONDS
        );
        futures.add(future);
    }

    private void executeAction(IrcClient client) {
        if (!running) return;

        try {
            if (client.status == IrcClient.STATUS_CONNECTED) {
                int roll = random.nextInt(100);
                int action = selectAction(roll);

                if (action == ACTION_MESSAGE && ActivityConfig.burstEnabled
                        && random.nextInt(100) < 15) {
                    executeBurst(client);
                } else {
                    performAction(client, action);
                }
            }
            // If not connected, skip this tick but keep rescheduling
        } catch (Exception ex) {
            // don't let one failure kill the scheduler
        }

        long nextDelay = randomInterval();
        scheduleNext(client, nextDelay);
    }

    private int selectAction(int roll) {
        if (roll < 40) return ACTION_MESSAGE;
        if (roll < 50) return ACTION_CTCP;
        if (roll < 60) return ACTION_JOIN;
        if (roll < 70) return ACTION_PART;
        if (roll < 75) return ACTION_TOPIC;
        if (roll < 80) return ACTION_NICK;
        if (roll < 85) return ACTION_AWAY;
        if (roll < 90) return ACTION_NOTICE;
        if (roll < 95) return ACTION_PRIVMSG;
        return ACTION_DISCONNECT;
    }

    private void performAction(IrcClient client, int action) {
        // Use a channel the client has actually joined if possible
        String channel;
        if (!client.joinedChannels.isEmpty()) {
            channel = client.joinedChannels.get(random.nextInt(client.joinedChannels.size()));
        } else {
            channel = "#room";
        }

        switch (action) {
            case ACTION_MESSAGE -> {
                String msg = resolvePlaceholders(randomFrom(ActivityConfig.messageCorpus), client, channel);
                client.sendToServer("PRIVMSG %s :%s\r\n".formatted(channel, msg));
            }
            case ACTION_CTCP -> {
                String act = randomFrom(ActivityConfig.actionCorpus);
                client.sendToServer("PRIVMSG %s :\u0001ACTION %s\u0001\r\n".formatted(channel, act));
            }
            case ACTION_JOIN -> {
                String newChannel = ActivityConfig.channelPrefix + random.nextInt(ActivityConfig.maxChannels);
                client.sendToServer("JOIN %s\r\n".formatted(newChannel));
            }
            case ACTION_PART -> {
                // Only part channels we've actually joined, and never part #room
                if (client.joinedChannels.size() > 1) {
                    List<String> partable = client.joinedChannels.stream()
                        .filter(ch -> !ch.equalsIgnoreCase("#room"))
                        .collect(java.util.stream.Collectors.toList());
                    if (!partable.isEmpty()) {
                        String partCh = partable.get(random.nextInt(partable.size()));
                        client.sendToServer("PART %s :leaving for now\r\n".formatted(partCh));
                        // Rejoin after a random delay (20-60 seconds)
                        if (executor != null && !executor.isShutdown()) {
                            executor.schedule(() -> {
                                client.sendToServer("JOIN %s\r\n".formatted(partCh));
                            }, 20_000 + random.nextInt(40_000), TimeUnit.MILLISECONDS);
                        }
                    }
                }
            }
            case ACTION_TOPIC -> {
                String topic = resolvePlaceholders(randomFrom(ActivityConfig.topicCorpus), client, channel);
                client.sendToServer("TOPIC %s :%s\r\n".formatted(channel, topic));
            }
            case ACTION_NICK -> {
                String newNick = client.name + "_" + random.nextInt(999);
                client.sendToServer("NICK %s\r\n".formatted(newNick));
                if (executor != null && !executor.isShutdown()) {
                    executor.schedule(() -> {
                        client.sendToServer("NICK %s\r\n".formatted(client.name));
                    }, 10_000 + random.nextInt(20_000), TimeUnit.MILLISECONDS);
                }
            }
            case ACTION_AWAY -> {
                client.sendToServer("AWAY :be right back\r\n");
                if (executor != null && !executor.isShutdown()) {
                    executor.schedule(() -> {
                        client.sendToServer("AWAY\r\n");
                    }, 15_000 + random.nextInt(30_000), TimeUnit.MILLISECONDS);
                }
            }
            case ACTION_NOTICE -> {
                String notice = resolvePlaceholders(randomFrom(ActivityConfig.noticeCorpus), client, channel);
                client.sendToServer("NOTICE %s :%s\r\n".formatted(channel, notice));
            }
            case ACTION_PRIVMSG -> {
                if (ClientPanel.clinets.size() > 1) {
                    ClientPanel target = ClientPanel.clinets.get(random.nextInt(ClientPanel.clinets.size()));
                    if (target.client != client) {
                        String msg = resolvePlaceholders(randomFrom(ActivityConfig.messageCorpus), client, channel);
                        client.sendToServer("PRIVMSG %s :%s\r\n".formatted(target.client.name, msg));
                    }
                }
            }
            case ACTION_DISCONNECT -> {
                client.disconnect();
                // Reconnect after a random delay (30-90 seconds)
                if (executor != null && !executor.isShutdown()) {
                    executor.schedule(() -> {
                        client.reconnect();
                    }, 30_000 + random.nextInt(60_000), TimeUnit.MILLISECONDS);
                }
            }
        }
    }

    private void executeBurst(IrcClient client) {
        int count = ActivityConfig.burstMinMessages
            + random.nextInt(ActivityConfig.burstMaxMessages - ActivityConfig.burstMinMessages + 1);
        String channel;
        if (!client.joinedChannels.isEmpty()) {
            channel = client.joinedChannels.get(random.nextInt(client.joinedChannels.size()));
        } else {
            channel = "#room";
        }

        for (int i = 0; i < count; i++) {
            String msg = resolvePlaceholders(randomFrom(ActivityConfig.messageCorpus), client, channel);
            client.sendToServer("PRIVMSG %s :%s\r\n".formatted(channel, msg));
            try {
                TimeUnit.MILLISECONDS.sleep(ActivityConfig.burstDelayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private long randomInterval() {
        return ActivityConfig.minInterval
            + (long)(random.nextDouble() * (ActivityConfig.maxInterval - ActivityConfig.minInterval));
    }

    private String randomFrom(String[] corpus) {
        return corpus[random.nextInt(corpus.length)];
    }

    private String resolvePlaceholders(String template, IrcClient client, String channel) {
        return template
            .replace("{nick}", client.name)
            .replace("{channel}", channel)
            .replace("{time}", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
    }
}
