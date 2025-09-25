import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.util.Arrays;
 class AIChatbotGUI extends JFrame {
    // --- Storage arrays (capacity 200 for FAQs and 500 for messages)
    private String[] faqQuestions = new String[200];
    private String[] faqAnswers = new String[200];
    private int faqCount = 0;

    private String[] messages = new String[500]; // alternating "USER:..." or "BOT:..."
    private int msgCount = 0;

    // GUI components
    private JPanel chatPanel; // holds bubbles vertically
    private JScrollPane chatScroll;
    private JTextField inputField;
    private JButton sendButton;
    private JLabel statusLabel;

    // Wallpaper image
    private Image wallpaper;

    public AIChatbotGUI() {
        setTitle("AI Chatbot");
        setSize(700, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Load wallpaper (try resource, else plain color)
        try {
            // Use a bundled image path or file path; replace with your own if desired
            wallpaper = Toolkit.getDefaultToolkit().getImage(getClass().getResource("/wallpaper.jpg"));
        } catch (Exception e) {
            wallpaper = null;
        }

        // Top: title bar
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel("🤖 Ushna Chatbot");
        title.setFont(new Font("SansSerif", Font.BOLD, 20));
        title.setBorder(BorderFactory.createEmptyBorder(10, 15, 10, 15));
        top.add(title, BorderLayout.WEST);

        statusLabel = new JLabel("Type a message — or teach me like: teach:question|answer");
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        statusLabel.setBorder(BorderFactory.createEmptyBorder(10, 0, 10, 15));
        top.add(statusLabel, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);

        // Center: chat area with custom wallpaper background
        chatPanel = new JPanel();
        chatPanel.setLayout(new BoxLayout(chatPanel, BoxLayout.Y_AXIS));
        chatPanel.setOpaque(false); // painting handled by parent
        chatPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Wrap chatPanel in a custom background panel that paints wallpaper
        JPanel bgPanel = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (wallpaper != null) {
                    // scale wallpaper to fill (maintain aspect => simple scale)
                    g.drawImage(wallpaper, 0, 0, getWidth(), getHeight(), this);
                } else {
                    // fallback gradient light background
                    Graphics2D g2 = (Graphics2D) g;
                    g2.setPaint(new GradientPaint(0, 0, new Color(245, 247, 255),
                            0, getHeight(), new Color(230, 238, 255)));
                    g2.fillRect(0, 0, getWidth(), getHeight());
                }
            }
        };
        bgPanel.setBorder(BorderFactory.createLineBorder(new Color(200,200,200)));
        bgPanel.add(chatPanel, BorderLayout.PAGE_START);

        chatScroll = new JScrollPane(bgPanel,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        chatScroll.getVerticalScrollBar().setUnitIncrement(16);
        chatScroll.setBorder(null);
        add(chatScroll, BorderLayout.CENTER);

        // Bottom: input area
        JPanel inputPanel = new JPanel(new BorderLayout(8, 8));
        inputPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        inputPanel.setOpaque(false);
        inputField = new JTextField();
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 16));
        sendButton = new JButton("Send");
        sendButton.setFont(new Font("SansSerif", Font.BOLD, 14));

        inputPanel.add(inputField, BorderLayout.CENTER);
        inputPanel.add(sendButton, BorderLayout.EAST);

        add(inputPanel, BorderLayout.SOUTH);

        // UI polish
        sendButton.setBackground(new Color(60, 150, 255));
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        sendButton.setBorder(new RoundedBorder(10));

        // Initialize some default FAQs (pre-trained)
        seedDefaultFaqs();

        // Action: send message on button or Enter
        sendButton.addActionListener(e -> handleSend());
        inputField.addActionListener(e -> handleSend());

        // Show greeting
        addBotMessage("Hello! I am AI Chatbot. Ask me anything");

        setVisible(true);
    }

    // --- Core: handle sending user input
    private void handleSend() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        addUserMessage(text);
        inputField.setText("");

        // If training command: format teach:question|answer
        if (text.toLowerCase().startsWith("teach:")) {
            boolean ok = processTeachCommand(text);
            if (ok) addBotMessage("Thanks! I've been taught that.");
            else addBotMessage("Teach format incorrect. Use: teach:question|answer");
            return;
        }

        // else get bot response (NLP)
        String reply = generateReply(text);
        // small delay simulation (SwingUtilities.invokeLater)
        addBotMessage(reply);
    }

    // --- Store and display user message bubble
    private void addUserMessage(String text) {
        messages[msgCount++] = "USER:" + text;
        JPanel bubble = createBubble(text, true);
        chatPanel.add(Box.createVerticalStrut(8));
        chatPanel.add(bubble);
        refreshChat();
    }

    // --- Store and display bot message bubble
    private void addBotMessage(String text) {
        messages[msgCount++] = "BOT:" + text;
        JPanel bubble = createBubble(text, false);
        chatPanel.add(Box.createVerticalStrut(8));
        chatPanel.add(bubble);
        refreshChat();
    }

    // --- Bring scroll to bottom and repaint
    private void refreshChat() {
        chatPanel.revalidate();
        chatPanel.repaint();
        SwingUtilities.invokeLater(() -> {
            JScrollBar sb = chatScroll.getVerticalScrollBar();
            sb.setValue(sb.getMaximum());
        });
    }

    // --- Create a rounded bubble panel (user = right, bot = left)
    private JPanel createBubble(String text, boolean isUser) {
        JPanel wrapper = new JPanel();
        wrapper.setOpaque(false);
        wrapper.setLayout(new BorderLayout());

        Bubble bubble = new Bubble(text, isUser);
        if (isUser) {
            wrapper.add(bubble, BorderLayout.EAST);
        } else {
            wrapper.add(bubble, BorderLayout.WEST);
        }
        return wrapper;
    }

    // --- Simple NLP / matching logic
    private String generateReply(String userText) {
        String cleaned = normalize(userText);

        // 1) direct exact match in stored FAQs
        for (int i = 0; i < faqCount; i++) {
            if (normalize(faqQuestions[i]).equals(cleaned)) {
                return faqAnswers[i];
            }
        }

        // 2) keyword / token overlap scoring
        String[] tokens = tokenize(cleaned);
        int bestIdx = -1;
        double bestScore = 0.0;
        for (int i = 0; i < faqCount; i++) {
            String[] qTokens = tokenize(normalize(faqQuestions[i]));
            double score = tokenOverlapScore(tokens, qTokens);
            if (score > bestScore) {
                bestScore = score;
                bestIdx = i;
            }
        }
        if (bestScore > 0.25 && bestIdx != -1) {
            return faqAnswers[bestIdx];
        }

        // 3) fallback small rule-based responses
        if (containsAny(cleaned, new String[]{"hello","hi","hey","salam"})) {
            return "Hi! How can I help you today?";
        }
        if (containsAny(cleaned, new String[]{"how are you", "how r u", "how ru"})) {
            return "I'm fine, thank you! Ready to help you. 😊";
        }
        if (containsAny(cleaned, new String[]{"thanks","thank you","thx"})) {
            return "You're welcome!";
        }

        // 4) if not matched, offer to be taught
        return "I don't know the answer yet. You can teach me: teach:question|answer";
    }

    // --- Teach command processing: teach:question|answer
    private boolean processTeachCommand(String text) {
        String payload = text.substring(6).trim(); // after "teach:"
        String[] parts = payload.split("\\|", 2);
        if (parts.length != 2) return false;
        String q = parts[0].trim();
        String a = parts[1].trim();
        if (q.isEmpty() || a.isEmpty()) return false;

        // Add to FAQ arrays
        if (faqCount < faqQuestions.length) {
            faqQuestions[faqCount] = q;
            faqAnswers[faqCount] = a;
            faqCount++;
            return true;
        } else {
            return false;
        }
    }

    // --- Utilities: normalization, tokenization, scoring
    private String normalize(String s) {
        return s.toLowerCase().replaceAll("[^a-z0-9\\s]", "").trim();
    }

    private String[] tokenize(String s) {
        if (s.isEmpty()) return new String[0];
        return Arrays.stream(s.split("\\s+"))
                .filter(tok -> tok.length() > 0)
                .toArray(String[]::new);
    }

    private double tokenOverlapScore(String[] a, String[] b) {
        if (a.length == 0 || b.length == 0) return 0.0;
        int common = 0;
        for (String x : a) for (String y : b) if (x.equals(y)) common++;
        // normalized overlap
        return (double) common / Math.max(a.length, b.length);
    }

    private boolean containsAny(String s, String[] candidates) {
        for (String c : candidates) if (s.contains(c)) return true;
        return false;
    }

    // --- Seed some default FAQ pairs
    private void seedDefaultFaqs() {
        addFaq("what is your name", "I'm AI, your friendly chatbot.");
        addFaq("how to use teach", "Type: teach:question|answer to add a new FAQ.");
        addFaq("what is AI?", "AI stands for Artificial Intelligence, which enables machines to think and learn like humans.");
        addFaq("what is machine learning?", "Machine Learning is a subset of AI that allows computers to learn from data.");
        addFaq("what is Java?", "Java is a popular programming language used to build applications on multiple platforms.");
        addFaq("what is NLP?", "NLP stands for Natural Language Processing, used to understand and process human language.");
        addFaq("who created you?", "I was created by Ushna using Java as a learning project.");
        addFaq("how are you?", "I'm fine, thank you! Ready to chat and help you today.");
        addFaq("what is your favorite color?", "I like all colors equally, but I look good with a light blue theme!");


    }

    private void addFaq(String q, String a) {
        if (faqCount < faqQuestions.length) {
            faqQuestions[faqCount] = q;
            faqAnswers[faqCount] = a;
            faqCount++;
        }
    }

    // --- Rounded border class for send button and bubbles
    class RoundedBorder implements Border {
        private int radius;
        public RoundedBorder(int r) { radius = r; }
        public Insets getBorderInsets(Component c) { return new Insets(radius, radius, radius, radius); }
        public boolean isBorderOpaque() { return false; }
        public void paintBorder(Component c, Graphics g, int x, int y, int width, int height) {
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(180,180,180));
            g2.drawRoundRect(x, y, width-1, height-1, radius, radius);
        }
    }

    // --- Bubble component (custom painting + hover)
    class Bubble extends JComponent {
        private String text;
        private boolean isUser;
        private Color bgColor;
        private Color hoverColor;
        private boolean hovered = false;

        public Bubble(String text, boolean isUser) {
            this.text = text;
            this.isUser = isUser;
            if (isUser) {
                bgColor = new Color(75, 170, 255);
                hoverColor = new Color(55, 150, 235);
            } else {
                bgColor = new Color(240, 240, 245);
                hoverColor = new Color(225, 225, 235);
            }
            setOpaque(false);
            setPreferredSize(new Dimension(420, getTextHeight(text) + 20));
            setMaximumSize(new Dimension(500, 1000));

            // hover effect
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
            });
        }

        private int getTextHeight(String t) {
            FontMetrics fm = getFontMetrics(new Font("SansSerif", Font.PLAIN, 14));
            int lineHeight = fm.getHeight();
            int wraps = wrapLines(t, 40).length;
            return lineHeight * wraps;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int bubbleW = Math.min(480, Math.max(120, getPreferredSize().width));
            int arc = 20;

            // compute bubble box
            int bw = bubbleW;
            int bh = h - 6;
            int bx = isUser ? getWidth() - bw - 10 : 10;
            int by = 3;

            // background
            g2.setColor(hovered ? hoverColor : bgColor);
            RoundRectangle2D.Double rect = new RoundRectangle2D.Double(bx, by, bw, bh, arc, arc);
            g2.fill(rect);

            // border for bot bubble
            if (!isUser) {
                g2.setColor(new Color(200,200,210));
                g2.draw(rect);
            }

            // text
            g2.setFont(new Font("SansSerif", Font.PLAIN, 14));
            g2.setColor(isUser ? Color.WHITE : new Color(40,40,40));
            int textX = bx + 12;
            int textY = by + 18;
            String[] lines = wrapLines(text, 40);
            for (String line : lines) {
                g2.drawString(line, textX, textY);
                textY += g2.getFontMetrics().getHeight();
            }

            g2.dispose();
        }

        // simple word-wrapping by max words per line
        private String[] wrapLines(String s, int maxChars) {
            if (s.length() <= maxChars) return new String[]{s};
            String[] words = s.split(" ");
            StringBuilder line = new StringBuilder();
            java.util.List<String> out = new java.util.ArrayList<>();
            for (String w : words) {
                if (line.length() + w.length() + 1 > maxChars) {
                    out.add(line.toString().trim());
                    line = new StringBuilder();
                }
                line.append(w).append(" ");
            }
            if (line.length() > 0) out.add(line.toString().trim());
            return out.toArray(new String[0]);
        }
    }

    public static void main(String[] args) {
        // Swing look & feel
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception e) {}
        SwingUtilities.invokeLater(() -> new AIChatbotGUI());
    }
}
