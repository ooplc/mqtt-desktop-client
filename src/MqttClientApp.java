import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class MqttClientApp extends JFrame {
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final JTextField hostField = new JTextField("183.230.40.96");
    private final JTextField portField = new JTextField("1883");
    private final JTextField clientIdField = new JTextField("dev1");
    private final JTextField usernameField = new JTextField("98uHEEv82D");
    private final JPasswordField passwordField = new JPasswordField();
    private final JTextField subscribeTopicField = new JTextField("$sys/98uHEEv82D/dev1/#");
    private final JTextField publishTopicField = new JTextField("$sys/98uHEEv82D/dev1/dp/post/json");
    private final JTextField publishMessageField = new JTextField(
            "{\"SW_Flag\":[{\"v\":0}],\"SOS_Info\":[{\"v\":0}],\"gps\":[{\"v\":{\"lon\":108.89921,\"lat\":34.268685}}]}");
    private final JTextArea receivedArea = new JTextArea();
    private final JTextArea logArea = new JTextArea();
    private final JButton connectButton = new JButton("连接");
    private final JButton subscribeButton = new JButton("订阅主题");
    private final JButton publishButton = new JButton("发布主题");
    private final JButton clearButton = new JButton("清除数据");
    private final JButton resolveButton = new JButton("域名解析");
    private final JButton aboutButton = new JButton("关于软件");
    private final JCheckBox heartbeatCheckBox = new JCheckBox("心跳包");
    private final JSpinner qosSpinner = new JSpinner(new SpinnerNumberModel(0, 0, 2, 1));

    private volatile SimpleMqttClient mqttClient;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // The default Swing look and feel is acceptable if the Windows style is unavailable.
            }
            MqttClientApp app = new MqttClientApp();
            app.setVisible(true);
        });
    }

    public MqttClientApp() {
        super("MQTT客户端_v2.5(协议3.1.1)");
        setIconImage(createAppIcon());
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1120, 680));
        setSize(1280, 760);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(8, 8));

        add(buildMainContent(), BorderLayout.CENTER);
        wireActions();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                disconnectClient();
                dispose();
                System.exit(0);
            }
        });

        appendLog("程序已启动，等待连接。");
    }

    private JSplitPane buildMainContent() {
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildParamPanel(), buildInfoPanel());
        splitPane.setResizeWeight(0.5);
        splitPane.setDividerSize(8);
        splitPane.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        return splitPane;
    }

    private JPanel buildParamPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("参数信息"));
        GridBagConstraints gbc = baseConstraints();
        gbc.insets = new Insets(5, 8, 5, 8);

        int row = 0;
        row = addFormRow(panel, gbc, row, "MQTT服务器IP地址:", hostField);
        row = addFormRow(panel, gbc, row, "MQTT服务器端口号:", portField);
        row = addFormRow(panel, gbc, row, "MQTT客户端ID:", clientIdField);
        row = addFormRow(panel, gbc, row, "MQTT用户名:", usernameField);
        row = addFormRow(panel, gbc, row, "MQTT登录密码:", passwordField);

        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(connectButton, gbc);

        gbc.gridy = row++;
        panel.add(buildSubscribeRow(), gbc);

        row = addFormRow(panel, gbc, row, "发布主题格式:", publishTopicField);
        row = addFormRow(panel, gbc, row, "发布的消息:", publishMessageField);

        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(publishButton, gbc);

        receivedArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        receivedArea.setLineWrap(true);
        receivedArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(receivedArea);
        scrollPane.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.weightx = 1;
        gbc.weighty = 1;
        gbc.fill = GridBagConstraints.BOTH;
        panel.add(scrollPane, gbc);

        return panel;
    }

    private JPanel buildSubscribeRow() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = baseConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(subscribeTopicField, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0;
        gbc.insets = new Insets(0, 8, 0, 0);
        panel.add(subscribeButton, gbc);
        return panel;
    }

    private JPanel buildInfoPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createTitledBorder("提示信息"));

        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        logArea.setEditable(false);
        logArea.setLineWrap(true);
        logArea.setWrapStyleWord(true);
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(buildBottomBar(), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildBottomBar() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = baseConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.gridy = 0;

        gbc.gridx = 0;
        panel.add(new JLabel("QoS等级"), gbc);

        gbc.gridx = 1;
        panel.add(qosSpinner, gbc);

        gbc.gridx = 2;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(Box.createHorizontalGlue(), gbc);

        gbc.weightx = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.gridx = 3;
        panel.add(heartbeatCheckBox, gbc);

        gbc.gridx = 4;
        panel.add(clearButton, gbc);

        gbc.gridx = 5;
        panel.add(resolveButton, gbc);

        gbc.gridx = 6;
        panel.add(aboutButton, gbc);
        return panel;
    }

    private int addFormRow(JPanel panel, GridBagConstraints gbc, int row, String label, JTextField field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        gbc.weighty = 0;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.WEST;
        panel.add(new JLabel(label), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        panel.add(field, gbc);
        return row + 1;
    }

    private GridBagConstraints baseConstraints() {
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 0, 0);
        gbc.anchor = GridBagConstraints.CENTER;
        return gbc;
    }

    private void wireActions() {
        connectButton.addActionListener(e -> {
            if (isConnected()) {
                disconnectClient();
            } else {
                connectClient();
            }
        });
        subscribeButton.addActionListener(e -> subscribeTopic());
        publishButton.addActionListener(e -> publishMessage());
        clearButton.addActionListener(e -> {
            logArea.setText("");
            receivedArea.setText("");
        });
        resolveButton.addActionListener(e -> resolveHost());
        aboutButton.addActionListener(e -> JOptionPane.showMessageDialog(
                this,
                "MQTT客户端_v2.5(协议3.1.1)\n\n"
                        + "支持连接、订阅、发布、QoS 0/1/2、心跳包和域名解析。\n"
                        + "本程序使用 Java Swing 与内置 MQTT 3.1.1 协议实现。",
                "关于软件",
                JOptionPane.INFORMATION_MESSAGE));
        heartbeatCheckBox.addActionListener(e -> {
            SimpleMqttClient client = mqttClient;
            if (client != null) {
                client.setHeartbeatEnabled(heartbeatCheckBox.isSelected());
            }
        });
    }

    private void connectClient() {
        String host = hostField.getText().trim();
        String portText = portField.getText().trim();
        String clientId = clientIdField.getText().trim();
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());

        if (host.isEmpty() || portText.isEmpty() || clientId.isEmpty()) {
            appendLog("连接失败: 服务器地址、端口号和客户端ID不能为空。");
            return;
        }

        int port;
        try {
            port = Integer.parseInt(portText);
            if (port < 1 || port > 65535) {
                throw new NumberFormatException("端口超出范围");
            }
        } catch (NumberFormatException ex) {
            appendLog("连接失败: 端口号必须是 1-65535 的数字。");
            return;
        }

        setConnectionUiBusy(true);
        appendLog("正在连接 " + host + ":" + port + " ...");

        Thread thread = new Thread(() -> {
            SimpleMqttClient client = new SimpleMqttClient(new UiMqttListener());
            try {
                client.connect(host, port, clientId, username, password, 60);
                mqttClient = client;
                client.setHeartbeatEnabled(heartbeatCheckBox.isSelected());
                SwingUtilities.invokeLater(() -> setConnectedState(true));
            } catch (Exception ex) {
                client.closeQuietly();
                mqttClient = null;
                appendLog("连接失败: " + ex.getMessage());
                SwingUtilities.invokeLater(() -> setConnectedState(false));
            }
        }, "mqtt-connect");
        thread.setDaemon(true);
        thread.start();
    }

    private void disconnectClient() {
        SimpleMqttClient client = mqttClient;
        mqttClient = null;
        if (client != null) {
            client.disconnect();
        }
        setConnectedState(false);
    }

    private void subscribeTopic() {
        SimpleMqttClient client = mqttClient;
        if (client == null || !client.isConnected()) {
            appendLog("订阅失败: 请先连接 MQTT 服务器。");
            return;
        }
        String topic = subscribeTopicField.getText().trim();
        if (topic.isEmpty()) {
            appendLog("订阅失败: 订阅主题不能为空。");
            return;
        }
        int qos = currentQos();
        runWorker("mqtt-subscribe", () -> {
            try {
                client.subscribe(topic, qos);
            } catch (Exception ex) {
                appendLog("订阅失败: " + ex.getMessage());
            }
        });
    }

    private void publishMessage() {
        SimpleMqttClient client = mqttClient;
        if (client == null || !client.isConnected()) {
            appendLog("发布失败: 请先连接 MQTT 服务器。");
            return;
        }
        String topic = publishTopicField.getText().trim();
        String payload = publishMessageField.getText();
        if (topic.isEmpty()) {
            appendLog("发布失败: 发布主题不能为空。");
            return;
        }
        int qos = currentQos();
        runWorker("mqtt-publish", () -> {
            try {
                client.publish(topic, payload.getBytes(StandardCharsets.UTF_8), qos);
            } catch (Exception ex) {
                appendLog("发布失败: " + ex.getMessage());
            }
        });
    }

    private void resolveHost() {
        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            appendLog("域名解析失败: 服务器地址不能为空。");
            return;
        }
        runWorker("mqtt-resolve", () -> {
            try {
                InetAddress[] addresses = InetAddress.getAllByName(host);
                StringBuilder builder = new StringBuilder("域名解析: ").append(host);
                for (InetAddress address : addresses) {
                    builder.append(System.lineSeparator()).append("  ").append(address.getHostAddress());
                }
                appendLog(builder.toString());
            } catch (Exception ex) {
                appendLog("域名解析失败: " + ex.getMessage());
            }
        });
    }

    private void runWorker(String name, Runnable runnable) {
        Thread thread = new Thread(runnable, name);
        thread.setDaemon(true);
        thread.start();
    }

    private int currentQos() {
        Object value = qosSpinner.getValue();
        return value instanceof Number ? ((Number) value).intValue() : 0;
    }

    private boolean isConnected() {
        SimpleMqttClient client = mqttClient;
        return client != null && client.isConnected();
    }

    private void setConnectionUiBusy(boolean busy) {
        connectButton.setEnabled(!busy);
        subscribeButton.setEnabled(!busy);
        publishButton.setEnabled(!busy);
    }

    private void setConnectedState(boolean connected) {
        connectButton.setText(connected ? "断开" : "连接");
        connectButton.setEnabled(true);
        subscribeButton.setEnabled(true);
        publishButton.setEnabled(true);
    }

    private void appendReceived(String topic, byte[] payload) {
        String message = new String(payload, StandardCharsets.UTF_8);
        SwingUtilities.invokeLater(() -> {
            receivedArea.append("[" + now() + "] " + topic + System.lineSeparator());
            receivedArea.append(message + System.lineSeparator() + System.lineSeparator());
            receivedArea.setCaretPosition(receivedArea.getDocument().getLength());
        });
    }

    private void appendLog(String message) {
        SwingUtilities.invokeLater(() -> {
            logArea.append("[" + now() + "] " + message + System.lineSeparator());
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private static String now() {
        return LocalDateTime.now().format(TIME_FORMAT);
    }

    private BufferedImage createAppIcon() {
        BufferedImage image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(32, 112, 210));
        g.fillOval(3, 6, 18, 18);
        g.setColor(new Color(215, 48, 90, 210));
        g.fillOval(11, 8, 18, 18);
        g.dispose();
        return image;
    }

    private class UiMqttListener implements MqttListener {
        @Override
        public void onLog(String message) {
            appendLog(message);
        }

        @Override
        public void onPublish(String topic, byte[] payload) {
            appendReceived(topic, payload);
        }

        @Override
        public void onConnectionClosed(String reason) {
            mqttClient = null;
            appendLog(reason);
            SwingUtilities.invokeLater(() -> setConnectedState(false));
        }
    }

    private interface MqttListener {
        void onLog(String message);

        void onPublish(String topic, byte[] payload);

        void onConnectionClosed(String reason);
    }

    private static final class SimpleMqttClient implements Closeable {
        private static final int TYPE_CONNECT = 1;
        private static final int TYPE_CONNACK = 2;
        private static final int TYPE_PUBLISH = 3;
        private static final int TYPE_PUBACK = 4;
        private static final int TYPE_PUBREC = 5;
        private static final int TYPE_PUBREL = 6;
        private static final int TYPE_PUBCOMP = 7;
        private static final int TYPE_SUBSCRIBE = 8;
        private static final int TYPE_SUBACK = 9;
        private static final int TYPE_PINGREQ = 12;
        private static final int TYPE_PINGRESP = 13;
        private static final int TYPE_DISCONNECT = 14;

        private final MqttListener listener;
        private final AtomicBoolean running = new AtomicBoolean(false);
        private final AtomicInteger packetId = new AtomicInteger(1);
        private final Object writeLock = new Object();

        private Socket socket;
        private InputStream input;
        private OutputStream output;
        private Thread readerThread;
        private ScheduledExecutorService heartbeatExecutor;

        private SimpleMqttClient(MqttListener listener) {
            this.listener = Objects.requireNonNull(listener, "listener");
        }

        public void connect(String host, int port, String clientId, String username, String password, int keepAliveSeconds)
                throws IOException {
            socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), 10_000);
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(10_000);
            input = socket.getInputStream();
            output = socket.getOutputStream();

            sendConnect(clientId, username, password, keepAliveSeconds);
            Packet connAck = readPacket(input);
            if (connAck.packetType() != TYPE_CONNACK || connAck.body().length < 2) {
                throw new IOException("服务器未返回有效 CONNACK。");
            }
            int ackFlags = connAck.body()[0] & 0xFF;
            int returnCode = connAck.body()[1] & 0xFF;
            if (returnCode != 0) {
                throw new IOException("MQTT 登录失败，返回码: " + returnCodeDescription(returnCode));
            }

            socket.setSoTimeout(0);
            running.set(true);
            listener.onLog("与服务器连接成功。");
            listener.onLog("连接应答: ackFlags=" + ackFlags + ", returnCode=" + returnCode);
            listener.onLog("MQTT服务器登录成功。");
            startReader();
        }

        public boolean isConnected() {
            return running.get() && socket != null && socket.isConnected() && !socket.isClosed();
        }

        public void subscribe(String topic, int qos) throws IOException {
            ensureConnected();
            validateQos(qos);
            int id = nextPacketId();
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            writeTwoBytes(body, id);
            writeMqttString(body, topic);
            body.write(qos);
            sendPacket((TYPE_SUBSCRIBE << 4) | 0x02, body.toByteArray());
            listener.onLog("订阅请求已发送: " + topic + ", QoS=" + qos + ", packetId=" + id);
        }

        public void publish(String topic, byte[] payload, int qos) throws IOException {
            ensureConnected();
            validateQos(qos);
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            writeMqttString(body, topic);
            int id = -1;
            if (qos > 0) {
                id = nextPacketId();
                writeTwoBytes(body, id);
            }
            body.write(payload);
            int header = (TYPE_PUBLISH << 4) | (qos << 1);
            sendPacket(header, body.toByteArray());
            listener.onLog("数据发送成功: " + payload.length + " 字节, topic=" + topic
                    + (id > 0 ? ", packetId=" + id : ""));
        }

        public void setHeartbeatEnabled(boolean enabled) {
            if (enabled) {
                if (heartbeatExecutor != null && !heartbeatExecutor.isShutdown()) {
                    return;
                }
                heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "mqtt-heartbeat");
                    thread.setDaemon(true);
                    return thread;
                });
                heartbeatExecutor.scheduleAtFixedRate(() -> {
                    try {
                        if (isConnected()) {
                            sendPing();
                        }
                    } catch (Exception ex) {
                        listener.onLog("发送心跳失败: " + ex.getMessage());
                    }
                }, 5, 30, TimeUnit.SECONDS);
                listener.onLog("心跳包已开启。");
            } else {
                stopHeartbeat();
                listener.onLog("心跳包已关闭。");
            }
        }

        public void disconnect() {
            boolean wasRunning = running.getAndSet(false);
            stopHeartbeat();
            if (wasRunning) {
                try {
                    sendPacket(TYPE_DISCONNECT << 4, new byte[0]);
                    listener.onLog("已发送断开连接请求。");
                } catch (Exception ex) {
                    listener.onLog("断开连接时发送 DISCONNECT 失败: " + ex.getMessage());
                }
            }
            closeQuietly();
            if (wasRunning) {
                listener.onLog("已断开连接。");
            }
        }

        @Override
        public void close() {
            disconnect();
        }

        public void closeQuietly() {
            running.set(false);
            stopHeartbeat();
            closeQuietly(input);
            closeQuietly(output);
            closeQuietly(socket);
        }

        private void sendConnect(String clientId, String username, String password, int keepAliveSeconds) throws IOException {
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            writeMqttString(body, "MQTT");
            body.write(4);

            boolean hasUsername = username != null && !username.isEmpty();
            boolean hasPassword = password != null && !password.isEmpty();
            int flags = 0x02;
            if (hasPassword) {
                flags |= 0x40;
            }
            if (hasUsername || hasPassword) {
                flags |= 0x80;
            }
            body.write(flags);
            writeTwoBytes(body, keepAliveSeconds);

            writeMqttString(body, clientId);
            if (hasUsername || hasPassword) {
                writeMqttString(body, username == null ? "" : username);
            }
            if (hasPassword) {
                writeMqttString(body, password);
            }
            sendPacket(TYPE_CONNECT << 4, body.toByteArray());
        }

        private void startReader() {
            readerThread = new Thread(() -> {
                try {
                    while (running.get()) {
                        Packet packet = readPacket(input);
                        handlePacket(packet);
                    }
                } catch (EOFException ex) {
                    if (running.getAndSet(false)) {
                        stopHeartbeat();
                        closeQuietly();
                        listener.onConnectionClosed("连接已关闭。");
                    }
                } catch (Exception ex) {
                    if (running.getAndSet(false)) {
                        stopHeartbeat();
                        closeQuietly();
                        listener.onConnectionClosed("连接异常: " + ex.getMessage());
                    }
                }
            }, "mqtt-reader");
            readerThread.setDaemon(true);
            readerThread.start();
        }

        private void handlePacket(Packet packet) throws IOException {
            switch (packet.packetType()) {
                case TYPE_PUBLISH -> handlePublish(packet);
                case TYPE_PUBACK -> listener.onLog("发布应答: PUBACK, packetId=" + readPacketId(packet.body()));
                case TYPE_PUBREC -> {
                    int id = readPacketId(packet.body());
                    sendPacket((TYPE_PUBREL << 4) | 0x02, twoBytePayload(id));
                    listener.onLog("发布应答: PUBREC, 已发送 PUBREL, packetId=" + id);
                }
                case TYPE_PUBREL -> {
                    int id = readPacketId(packet.body());
                    sendPacket(TYPE_PUBCOMP << 4, twoBytePayload(id));
                    listener.onLog("收到 PUBREL, 已发送 PUBCOMP, packetId=" + id);
                }
                case TYPE_PUBCOMP -> listener.onLog("发布应答: PUBCOMP, packetId=" + readPacketId(packet.body()));
                case TYPE_SUBACK -> handleSubAck(packet.body());
                case TYPE_PINGRESP -> listener.onLog("心跳应答成功。");
                default -> listener.onLog("收到MQTT报文: type=" + packet.packetType() + ", len=" + packet.body().length);
            }
        }

        private void handlePublish(Packet packet) throws IOException {
            byte[] body = packet.body();
            if (body.length < 2) {
                throw new IOException("收到无效 PUBLISH 报文。");
            }
            int topicLength = readUnsignedShort(body, 0);
            int topicStart = 2;
            int topicEnd = topicStart + topicLength;
            if (topicEnd > body.length) {
                throw new IOException("收到无效 PUBLISH 主题长度。");
            }
            String topic = new String(body, topicStart, topicLength, StandardCharsets.UTF_8);
            int offset = topicEnd;
            int qos = (packet.flags() >> 1) & 0x03;
            int id = -1;
            if (qos > 0) {
                if (offset + 2 > body.length) {
                    throw new IOException("收到无效 PUBLISH 报文标识符。");
                }
                id = readUnsignedShort(body, offset);
                offset += 2;
            }
            byte[] payload = Arrays.copyOfRange(body, offset, body.length);
            listener.onLog("len:" + payload.length + ", Data:" + topic + new String(payload, StandardCharsets.UTF_8));
            listener.onPublish(topic, payload);

            if (qos == 1) {
                sendPacket(TYPE_PUBACK << 4, twoBytePayload(id));
                listener.onLog("消息质量等级:" + qos + ", 已发送 PUBACK, packetId=" + id);
            } else if (qos == 2) {
                sendPacket(TYPE_PUBREC << 4, twoBytePayload(id));
                listener.onLog("消息质量等级:" + qos + ", 已发送 PUBREC, packetId=" + id);
            } else {
                listener.onLog("消息质量等级:" + qos);
            }
        }

        private void handleSubAck(byte[] body) throws IOException {
            if (body.length < 3) {
                throw new IOException("收到无效 SUBACK 报文。");
            }
            int id = readUnsignedShort(body, 0);
            for (int i = 2; i < body.length; i++) {
                int code = body[i] & 0xFF;
                if (code == 0x80) {
                    listener.onLog("主题订阅失败: packetId=" + id);
                } else {
                    listener.onLog("主题订阅成功。");
                    listener.onLog("消息质量等级:" + code + ", packetId=" + id);
                }
            }
        }

        private void sendPing() throws IOException {
            ensureConnected();
            sendPacket(TYPE_PINGREQ << 4, new byte[0]);
            listener.onLog("发送心跳包。");
        }

        private void sendPacket(int fixedHeader, byte[] body) throws IOException {
            synchronized (writeLock) {
                if (output == null) {
                    throw new IOException("输出流未打开。");
                }
                output.write(fixedHeader);
                writeRemainingLength(output, body.length);
                output.write(body);
                output.flush();
            }
        }

        private void ensureConnected() throws IOException {
            if (!isConnected()) {
                throw new IOException("MQTT 客户端未连接。");
            }
        }

        private int nextPacketId() {
            int id = packetId.getAndUpdate(value -> value >= 65535 ? 1 : value + 1);
            return id == 0 ? nextPacketId() : id;
        }

        private void stopHeartbeat() {
            if (heartbeatExecutor != null) {
                heartbeatExecutor.shutdownNow();
                heartbeatExecutor = null;
            }
        }

        private static Packet readPacket(InputStream input) throws IOException {
            int header = input.read();
            if (header < 0) {
                throw new EOFException();
            }
            int remainingLength = readRemainingLength(input);
            byte[] body = input.readNBytes(remainingLength);
            if (body.length != remainingLength) {
                throw new EOFException();
            }
            return new Packet((header >> 4) & 0x0F, header & 0x0F, body);
        }

        private static int readRemainingLength(InputStream input) throws IOException {
            int multiplier = 1;
            int value = 0;
            int encodedByte;
            int count = 0;
            do {
                encodedByte = input.read();
                if (encodedByte < 0) {
                    throw new EOFException();
                }
                value += (encodedByte & 127) * multiplier;
                multiplier *= 128;
                count++;
                if (count > 4) {
                    throw new IOException("MQTT Remaining Length 编码无效。");
                }
            } while ((encodedByte & 128) != 0);
            return value;
        }

        private static void writeRemainingLength(OutputStream output, int length) throws IOException {
            int value = length;
            do {
                int encodedByte = value % 128;
                value /= 128;
                if (value > 0) {
                    encodedByte |= 128;
                }
                output.write(encodedByte);
            } while (value > 0);
        }

        private static void writeMqttString(ByteArrayOutputStream output, String value) throws IOException {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 65535) {
                throw new IOException("MQTT 字符串长度超过 65535 字节。");
            }
            writeTwoBytes(output, bytes.length);
            output.write(bytes);
        }

        private static void writeTwoBytes(ByteArrayOutputStream output, int value) {
            output.write((value >> 8) & 0xFF);
            output.write(value & 0xFF);
        }

        private static byte[] twoBytePayload(int value) {
            return new byte[]{(byte) ((value >> 8) & 0xFF), (byte) (value & 0xFF)};
        }

        private static int readPacketId(byte[] body) throws IOException {
            if (body.length < 2) {
                throw new IOException("MQTT 报文缺少 packetId。");
            }
            return readUnsignedShort(body, 0);
        }

        private static int readUnsignedShort(byte[] bytes, int offset) {
            return ((bytes[offset] & 0xFF) << 8) | (bytes[offset + 1] & 0xFF);
        }

        private static void validateQos(int qos) throws IOException {
            if (qos < 0 || qos > 2) {
                throw new IOException("QoS 等级必须是 0、1 或 2。");
            }
        }

        private static String returnCodeDescription(int code) {
            return switch (code) {
                case 1 -> "1 - 协议版本不支持";
                case 2 -> "2 - 客户端ID不合格";
                case 3 -> "3 - 服务端不可用";
                case 4 -> "4 - 用户名或密码错误";
                case 5 -> "5 - 未授权";
                default -> String.valueOf(code);
            };
        }

        private static void closeQuietly(Closeable closeable) {
            if (closeable == null) {
                return;
            }
            try {
                closeable.close();
            } catch (IOException ignored) {
                // Nothing to do while closing.
            }
        }
    }

    private record Packet(int packetType, int flags, byte[] body) {
    }
}
