package tg.univlome.catarsis;

import javafx.animation.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.util.Duration;

import javax.jms.*;
import org.apache.activemq.artemis.jms.client.ActiveMQConnectionFactory;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

public class App extends Application {

    // ── CONFIG ──────────────────────────────────────────────────────────────
    private static final String TOPIC_NAME = "chat.topic";

    // ── PALETTE ─────────────────────────────────────────────────────────────
    private static final String BG_DEEP     = "#0f0f1a";
    private static final String BG_PANEL    = "#16213e";
    private static final String BG_BUBBLE   = "#1e1e30";
    private static final String ACCENT      = "#534ab7";
    private static final String ACCENT_LITE = "#7f77dd";
    private static final String TEXT_MAIN   = "#e8e8f4";
    private static final String TEXT_MUTED  = "#888899";
    private static final String ONLINE_CLR  = "#1d9e75";

    private static final String[] AVATAR_COLORS = {
        "#d4537e", "#e24b4a", "#ef9f27", "#97c459",
        "#1d9e75", "#378add", "#7f77dd", "#f0997b"
    };

    // ── STATE ────────────────────────────────────────────────────────────────
    private String               username;   // ← dynamique désormais
    private Stage                primaryStage;

    private Connection           connection;
    private Session              session;
    private MessageProducer      producer;
    private MessageConsumer      consumer;

    private VBox                 messagesBox;
    private ScrollPane           scrollPane;
    private TextField            inputField;
    private Button               sendBtn;
    private Label                statusDot;

    private final Map<String, String> avatarColors = new HashMap<>();
    private final DateTimeFormatter   timeFmt =
            DateTimeFormatter.ofPattern("HH:mm");

    // ─────────────────────────────────────────────────────────────────────────
    @Override
    public void start(Stage stage) {
        this.primaryStage = stage;
        showLoginScreen();
    }

    // ── LOGIN SCREEN ──────────────────────────────────────────────────────────
    private void showLoginScreen() {
        // ---- Avatar icon ----
        Circle iconCircle = new Circle(32);
        iconCircle.setFill(Color.web(ACCENT));

        Label iconLbl = new Label("⬡");
        iconLbl.setFont(Font.font("System", FontWeight.BOLD, 22));
        iconLbl.setTextFill(Color.WHITE);

        StackPane iconPane = new StackPane(iconCircle, iconLbl);

        // ---- Title ----
        Label title = new Label("JMS Chat");
        title.setFont(Font.font("System", FontWeight.SEMI_BOLD, 20));
        title.setTextFill(Color.web(TEXT_MAIN));

        Label subtitle = new Label("Entrez votre nom pour rejoindre");
        subtitle.setFont(Font.font("System", 13));
        subtitle.setTextFill(Color.web(TEXT_MUTED));

        VBox titleBox = new VBox(4, title, subtitle);
        titleBox.setAlignment(Pos.CENTER);

        // ---- Input label ----
        Label fieldLabel = new Label("VOTRE NOM");
        fieldLabel.setFont(Font.font("System", FontWeight.BOLD, 11));
        fieldLabel.setTextFill(Color.web(TEXT_MUTED));

        // ---- Name field ----
        TextField nameField = new TextField();
        nameField.setPromptText("ex : Alice");
        nameField.setFont(Font.font("System", 14));
        nameField.setStyle(
            "-fx-background-color: " + BG_BUBBLE + ";" +
            "-fx-text-fill: " + TEXT_MAIN + ";" +
            "-fx-prompt-text-fill: " + TEXT_MUTED + ";" +
            "-fx-background-radius: 22;" +
            "-fx-padding: 10 16 10 16;" +
            "-fx-border-color: rgba(127,119,221,0.35);" +
            "-fx-border-radius: 22;" +
            "-fx-border-width: 1;"
        );

        // Focus glow
        nameField.focusedProperty().addListener((obs, ov, focused) -> {
            String border = focused
                ? "-fx-border-color: " + ACCENT_LITE + ";"
                : "-fx-border-color: rgba(127,119,221,0.35);";
            nameField.setStyle(
                "-fx-background-color: " + BG_BUBBLE + ";" +
                "-fx-text-fill: " + TEXT_MAIN + ";" +
                "-fx-prompt-text-fill: " + TEXT_MUTED + ";" +
                "-fx-background-radius: 22;" +
                "-fx-padding: 10 16 10 16;" +
                border +
                "-fx-border-radius: 22;" +
                "-fx-border-width: 1;"
            );
        });

        VBox fieldBox = new VBox(6, fieldLabel, nameField);

        // ---- Error label (caché par défaut) ----
        Label errorLbl = new Label("⚠ Le nom ne peut pas être vide");
        errorLbl.setFont(Font.font("System", 11));
        errorLbl.setTextFill(Color.web("#e24b4a"));
        errorLbl.setVisible(false);

        // ---- Join button ----
        Button joinBtn = new Button("→  Rejoindre le chat");
        joinBtn.setFont(Font.font("System", FontWeight.SEMI_BOLD, 14));
        joinBtn.setMaxWidth(Double.MAX_VALUE);
        joinBtn.setStyle(
            "-fx-background-color: " + ACCENT + ";" +
            "-fx-text-fill: white;" +
            "-fx-background-radius: 22;" +
            "-fx-padding: 11 20 11 20;" +
            "-fx-cursor: hand;"
        );
        joinBtn.setOnMouseEntered(e -> joinBtn.setStyle(
            "-fx-background-color: " + ACCENT_LITE + ";" +
            "-fx-text-fill: white;" +
            "-fx-background-radius: 22;" +
            "-fx-padding: 11 20 11 20;" +
            "-fx-cursor: hand;"
        ));
        joinBtn.setOnMouseExited(e -> joinBtn.setStyle(
            "-fx-background-color: " + ACCENT + ";" +
            "-fx-text-fill: white;" +
            "-fx-background-radius: 22;" +
            "-fx-padding: 11 20 11 20;" +
            "-fx-cursor: hand;"
        ));

        // ---- Topic badge ----
        Label topicBadge = new Label("⬡ " + TOPIC_NAME);
        topicBadge.setFont(Font.font("System", 10));
        topicBadge.setTextFill(Color.web(ACCENT_LITE));
        topicBadge.setStyle(
            "-fx-background-color: rgba(83,74,183,0.2);" +
            "-fx-padding: 3 10 3 10;" +
            "-fx-background-radius: 20;"
        );

        // ---- Card layout ----
        VBox card = new VBox(20,
            iconPane, titleBox, fieldBox, errorLbl, joinBtn, topicBadge
        );
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(36, 32, 32, 32));
        card.setMaxWidth(320);
        card.setStyle(
            "-fx-background-color: " + BG_PANEL + ";" +
            "-fx-background-radius: 20;" +
            "-fx-border-color: rgba(255,255,255,0.08);" +
            "-fx-border-radius: 20;" +
            "-fx-border-width: 1;"
        );

        // ---- Entry animation ----
        card.setOpacity(0);
        card.setTranslateY(24);

        StackPane root = new StackPane(card);
        root.setAlignment(Pos.CENTER);
        root.setStyle("-fx-background-color: " + BG_DEEP + ";");

        Scene scene = new Scene(root, 440, 580);
        primaryStage.setTitle("JMS Chat · Connexion");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(340);
        primaryStage.setMinHeight(480);
        primaryStage.show();

        // Animate in
        FadeTransition fade = new FadeTransition(Duration.millis(350), card);
        fade.setFromValue(0); fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(350), card);
        slide.setFromY(24); slide.setToY(0);
        new ParallelTransition(fade, slide).play();

        // ---- Actions ----
        Runnable doJoin = () -> {
            String name = nameField.getText().trim();
            if (name.isEmpty()) {
                errorLbl.setVisible(true);
                // Shake animation
                TranslateTransition shake = new TranslateTransition(Duration.millis(60), card);
                shake.setFromX(0); shake.setToX(8);
                shake.setAutoReverse(true); shake.setCycleCount(4);
                shake.play();
                return;
            }
            errorLbl.setVisible(false);
            username = name;
            launchChat();
        };

        joinBtn.setOnAction(e -> doJoin.run());
        nameField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) doJoin.run();
        });
    }

    // ── CHAT SCREEN ───────────────────────────────────────────────────────────
    private void launchChat() {
        buildUI();
        initJMS();
    }

    private void buildUI() {
        HBox header = buildHeader();

        messagesBox = new VBox(10);
        messagesBox.setPadding(new Insets(14, 12, 14, 12));
        messagesBox.setStyle("-fx-background-color: " + BG_DEEP + ";");

        scrollPane = new ScrollPane(messagesBox);
        scrollPane.setFitToWidth(true);
        scrollPane.setStyle(
            "-fx-background: " + BG_DEEP + ";" +
            "-fx-background-color: " + BG_DEEP + ";" +
            "-fx-border-width: 0;"
        );
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        messagesBox.heightProperty().addListener((obs, ov, nv) ->
            scrollPane.setVvalue(1.0)
        );

        HBox inputBar = buildInputBar();

        BorderPane root = new BorderPane();
        root.setTop(header);
        root.setCenter(scrollPane);
        root.setBottom(inputBar);
        root.setStyle("-fx-background-color: " + BG_DEEP + ";");

        Scene scene = new Scene(root, 440, 640);
        scene.getStylesheets().add(
            "data:text/css," +
            ".scroll-bar { -fx-background-color: transparent; }" +
            ".scroll-bar .thumb { -fx-background-color: rgba(255,255,255,0.08);" +
            "  -fx-background-radius: 4; }" +
            ".scroll-bar .track { -fx-background-color: transparent; }"
        );

        primaryStage.setTitle("JMS Chat · " + username);
        primaryStage.setScene(scene);
    }

    // ── (le reste du code reste identique) ───────────────────────────────────

    private HBox buildHeader() {
        StackPane avatar = makeAvatarPane(username, 40);

        Label nameLabel = new Label(username);
        nameLabel.setFont(Font.font("System", FontWeight.SEMI_BOLD, 15));
        nameLabel.setTextFill(Color.web(TEXT_MAIN));

        statusDot = new Label("● Connexion…");
        statusDot.setFont(Font.font("System", 11));
        statusDot.setTextFill(Color.web(TEXT_MUTED));

        VBox nameBox = new VBox(2, nameLabel, statusDot);
        nameBox.setAlignment(Pos.CENTER_LEFT);

        Label topicBadge = new Label("⬡ " + TOPIC_NAME);
        topicBadge.setFont(Font.font("System", 10));
        topicBadge.setTextFill(Color.web(ACCENT_LITE));
        topicBadge.setStyle(
            "-fx-background-color: rgba(83,74,183,0.2);" +
            "-fx-padding: 3 8 3 8;" +
            "-fx-background-radius: 20;"
        );

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(12, avatar, nameBox, spacer, topicBadge);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(14, 16, 14, 16));
        header.setStyle(
            "-fx-background-color: " + BG_PANEL + ";" +
            "-fx-border-color: rgba(255,255,255,0.06);" +
            "-fx-border-width: 0 0 1 0;"
        );
        return header;
    }

    private HBox buildInputBar() {
        inputField = new TextField();
        inputField.setPromptText("Écrire un message…");
        inputField.setFont(Font.font("System", 14));
        inputField.setStyle(
            "-fx-background-color: " + BG_BUBBLE + ";" +
            "-fx-text-fill: " + TEXT_MAIN + ";" +
            "-fx-prompt-text-fill: " + TEXT_MUTED + ";" +
            "-fx-background-radius: 22;" +
            "-fx-padding: 10 16 10 16;" +
            "-fx-border-width: 0;"
        );
        HBox.setHgrow(inputField, Priority.ALWAYS);

        sendBtn = new Button("➤");
        sendBtn.setFont(Font.font("System", FontWeight.BOLD, 16));
        sendBtn.setStyle(
            "-fx-background-color: " + ACCENT + ";" +
            "-fx-text-fill: white;" +
            "-fx-background-radius: 50;" +
            "-fx-min-width: 42px;" +
            "-fx-min-height: 42px;" +
            "-fx-cursor: hand;"
        );
        sendBtn.setOnMouseEntered(e -> sendBtn.setStyle(
            "-fx-background-color: " + ACCENT_LITE + ";" +
            "-fx-text-fill: white;" +
            "-fx-background-radius: 50;" +
            "-fx-min-width: 42px;" +
            "-fx-min-height: 42px;" +
            "-fx-cursor: hand;"
        ));
        sendBtn.setOnMouseExited(e -> sendBtn.setStyle(
            "-fx-background-color: " + ACCENT + ";" +
            "-fx-text-fill: white;" +
            "-fx-background-radius: 50;" +
            "-fx-min-width: 42px;" +
            "-fx-min-height: 42px;" +
            "-fx-cursor: hand;"
        ));

        sendBtn.setOnAction(e -> sendMessage());
        inputField.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) sendMessage();
        });

        HBox bar = new HBox(10, inputField, sendBtn);
        bar.setAlignment(Pos.CENTER);
        bar.setPadding(new Insets(10, 14, 14, 14));
        bar.setStyle(
            "-fx-background-color: " + BG_PANEL + ";" +
            "-fx-border-color: rgba(255,255,255,0.06);" +
            "-fx-border-width: 1 0 0 0;"
        );
        return bar;
    }

    private void initJMS() {
        new Thread(() -> {
            try {
                ActiveMQConnectionFactory factory =
                    new ActiveMQConnectionFactory(
                        "tcp://localhost:61616", "admin", "admin"
                    );
                connection = factory.createConnection();
                connection.setClientID(username);   // ← nom dynamique
                session = connection.createSession(false, Session.CLIENT_ACKNOWLEDGE);
                Topic topic = session.createTopic(TOPIC_NAME);

                producer = session.createProducer(topic);
                consumer = session.createDurableSubscriber(topic, username);
                consumer.setMessageListener(message -> {
                    try {
                        if (message instanceof TextMessage tm) {
                            String text = tm.getText();
                            Platform.runLater(() -> addMessage(text, false));
                            message.acknowledge();
                        }
                    } catch (Exception e) { e.printStackTrace(); }
                });

                connection.start();

                Platform.runLater(() -> {
                    statusDot.setText("● Connecté · " + TOPIC_NAME);
                    statusDot.setTextFill(Color.web(ONLINE_CLR));
                    addSystemMessage("Connecté en tant que " + username);
                    pulseStatusDot();
                });

            } catch (Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> {
                    statusDot.setText("● Déconnecté");
                    statusDot.setTextFill(Color.web("#e24b4a"));
                    addSystemMessage("Erreur de connexion : " + e.getMessage());
                });
            }
        }, "jms-init").start();
    }

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        try {
            TextMessage msg = session.createTextMessage();
            msg.setText(username + " : " + text);
            producer.send(msg);
            inputField.clear();

            ScaleTransition sc = new ScaleTransition(Duration.millis(100), sendBtn);
            sc.setFromX(1); sc.setFromY(1);
            sc.setToX(0.88); sc.setToY(0.88);
            sc.setAutoReverse(true); sc.setCycleCount(2);
            sc.play();

        } catch (Exception e) {
            e.printStackTrace();
            addSystemMessage("Envoi échoué : " + e.getMessage());
        }
    }

    private void addMessage(String raw, boolean isSelf) {
        String[] parts = raw.split(" : ", 2);
        if (parts.length == 2) {
            String sender = parts[0].trim();
            String body   = parts[1].trim();
            boolean mine  = sender.equals(username);
            addChatBubble(sender, body, mine);
        } else {
            addSystemMessage(raw);
        }
    }

    private void addChatBubble(String sender, String body, boolean isMine) {
        String time = LocalTime.now().format(timeFmt);

        StackPane avatarPane = makeAvatarPane(sender, 30);

        Label bubble = new Label(body);
        bubble.setWrapText(true);
        bubble.setMaxWidth(260);
        bubble.setFont(Font.font("System", 13.5));
        bubble.setTextFill(Color.web(TEXT_MAIN));
        bubble.setStyle(
            "-fx-background-color: " + (isMine ? ACCENT : BG_BUBBLE) + ";" +
            "-fx-padding: 9 13 9 13;" +
            "-fx-background-radius: " + (isMine ? "14 14 2 14" : "14 14 14 2") + ";"
        );

        Label ts = new Label(time + (isMine ? "  ✓✓" : ""));
        ts.setFont(Font.font("System", 10));
        ts.setTextFill(Color.web(TEXT_MUTED));

        VBox contentBox;
        if (isMine) {
            contentBox = new VBox(3, bubble, ts);
            contentBox.setAlignment(Pos.BOTTOM_RIGHT);
        } else {
            Label senderLabel = new Label(sender);
            senderLabel.setFont(Font.font("System", 11));
            senderLabel.setTextFill(Color.web(TEXT_MUTED));
            contentBox = new VBox(3, senderLabel, bubble, ts);
            contentBox.setAlignment(Pos.BOTTOM_LEFT);
        }

        HBox row;
        if (isMine) {
            row = new HBox(8, contentBox);
            row.setAlignment(Pos.CENTER_RIGHT);
        } else {
            row = new HBox(8, avatarPane, contentBox);
            row.setAlignment(Pos.BOTTOM_LEFT);
        }
        row.setPadding(new Insets(0, 6, 0, 6));

        row.setOpacity(0);
        row.setTranslateY(isMine ? 12 : -4);
        messagesBox.getChildren().add(row);

        FadeTransition fade = new FadeTransition(Duration.millis(220), row);
        fade.setFromValue(0); fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(220), row);
        slide.setFromY(isMine ? 12 : 6); slide.setToY(0);

        new ParallelTransition(fade, slide).play();
    }

    private void addSystemMessage(String text) {
        Label lbl = new Label(text);
        lbl.setFont(Font.font("System", 11));
        lbl.setTextFill(Color.web(TEXT_MUTED));
        lbl.setStyle(
            "-fx-background-color: rgba(59,109,17,0.18);" +
            "-fx-padding: 4 12 4 12;" +
            "-fx-background-radius: 20;"
        );

        HBox row = new HBox(lbl);
        row.setAlignment(Pos.CENTER);
        row.setPadding(new Insets(4, 0, 4, 0));

        row.setOpacity(0);
        messagesBox.getChildren().add(row);
        FadeTransition ft = new FadeTransition(Duration.millis(400), row);
        ft.setFromValue(0); ft.setToValue(1);
        ft.play();
    }

    private StackPane makeAvatarPane(String name, int size) {
        String color = avatarColors.computeIfAbsent(name,
            n -> AVATAR_COLORS[Math.abs(n.hashCode()) % AVATAR_COLORS.length]
        );
        Circle circle = new Circle(size / 2.0);
        circle.setFill(Color.web(color));

        String initials = name.length() >= 1
            ? String.valueOf(name.charAt(0)).toUpperCase()
            : "?";

        Label lbl = new Label(initials);
        lbl.setFont(Font.font("System", FontWeight.SEMI_BOLD, size * 0.38));
        lbl.setTextFill(Color.WHITE);

        StackPane pane = new StackPane(circle, lbl);
        pane.setMinSize(size, size);
        pane.setMaxSize(size, size);
        return pane;
    }

    private void pulseStatusDot() {
        ScaleTransition pulse = new ScaleTransition(Duration.millis(900), statusDot);
        pulse.setFromX(1); pulse.setToX(1.08);
        pulse.setFromY(1); pulse.setToY(1.08);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        pulse.play();
    }

    @Override
    public void stop() throws Exception {
        if (connection != null) connection.close();
    }

    public static void main(String[] args) {
        launch();
    }
}