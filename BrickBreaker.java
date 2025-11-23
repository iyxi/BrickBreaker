import java.awt.*;
import java.awt.event.*;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.*;

public class BrickBreaker extends JPanel implements KeyListener, ActionListener, MouseListener, MouseMotionListener {
    private boolean play = false;
    private int score = 0;
    private int totalBricks = 0;
    private final Timer timer;
    private int delay = 8;
    
    private final int PARTICLE_COUNT = 30;
    private final Point[] particles = new Point[PARTICLE_COUNT];
    private final int[] particleSpeeds = new int[PARTICLE_COUNT];
    private final Random random = new Random();
    private int playerX = 310;
    private int ballPosX = 120;
    private int ballPosY = 350;
    private int ballDirX = -1;
    private int ballDirY = -2;
    private boolean ballOnPaddle = false;
    private int level = 1;
    private int lives = 5;
    private final int maxLives = 5;

    public enum Difficulty { EASY, MEDIUM, HARD, GOD_MODE, SPECIAL }
    private Difficulty difficulty = Difficulty.MEDIUM;

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    private enum GameState { MENU, DIFFICULTY, MISSIONS, PLAYING, INSTRUCTIONS, ABOUT, PAUSED }
    private GameState gameState = GameState.MENU;
    // Centered and wider buttons
    private final Rectangle startButton = new Rectangle(220, 280, 260, 55);
    private final Rectangle instructionsButton = new Rectangle(220, 355, 260, 55);
    private final Rectangle aboutButton = new Rectangle(220, 430, 260, 55);
    
    // Difficulty selection buttons
    private final Rectangle easyButton = new Rectangle(50, 220, 120, 50);
    private final Rectangle mediumButton = new Rectangle(190, 220, 120, 50);
    private final Rectangle hardButton = new Rectangle(330, 220, 120, 50);
    private final Rectangle godModeButton = new Rectangle(470, 220, 120, 50);
    private final Rectangle specialButton = new Rectangle(220, 340, 260, 50);
    
    // Pause / HUD buttons
    private final Rectangle pauseButton = new Rectangle(620, 12, 60, 30);

    // Pause menu action buttons (bounds updated dynamically)
    private final Rectangle resumeButton = new Rectangle(0,0,0,0);
    private final Rectangle restartButton = new Rectangle(0,0,0,0);
    private final Rectangle backToMenuButton = new Rectangle(0,0,0,0);
    private final Rectangle musicButton = new Rectangle(0,0,0,0);

    // Hover tracking for buttons
    private Rectangle hoveredButton = null;

    // Music toggle
    private boolean musicOn = true;

    // Missions screen buttons
    private final Rectangle missionStartButton = new Rectangle(0,0,0,0);
    private final Rectangle missionBackButton = new Rectangle(0,0,0,0);
    
    private final String instructions = """
        How to Play:

        Move the Paddle
        Use LEFT and RIGHT arrow keys

        Launch the Ball
        Press UP or ENTER key

        Game Goals
        Break all bricks to advance levels
        Collect power-ups for special abilities
        Try to achieve high score!

        Press ESC to return to menu
        """; 

    private final String about = """
        BrickBreaker Deluxe

        Version 1.0
        A classic arcade experience

        Features
        Dynamic paddle controls
        Multiple power-ups
        Progressive difficulty

        Press ESC to return to menu
        """;

    private final ArrayList<PowerUp> powerUps = new ArrayList<>();
    private MapGenerator map;
    
    private Font customFont = null;
    private static final Logger LOGGER = Logger.getLogger(BrickBreaker.class.getName());

    public BrickBreaker() {
        map = new MapGenerator(4, 7);
        totalBricks = 4 * 7;
        resetBall();
        
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            particles[i] = new Point(random.nextInt(692), random.nextInt(592));
            particleSpeeds[i] = random.nextInt(3) + 1;
        }

        loadCustomFont();
        timer = new Timer(delay, this);
        timer.start();
    }

    public void initListeners() {
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        requestFocusInWindow();
    }

    private void updateDifficultyButtonBounds() {
        int topMargin = 60;
        int contentWidth = getWidth() - 40;
        int buttonWidth = Math.min(360, contentWidth);
        int buttonHeight = 48;
        int gap = 14;
        int yStart = topMargin + 50;
        int centerX = (getWidth() - buttonWidth) / 2;
        
        easyButton.setBounds(centerX, yStart, buttonWidth, buttonHeight);
        mediumButton.setBounds(centerX, yStart + (buttonHeight + gap) * 1, buttonWidth, buttonHeight);
        hardButton.setBounds(centerX, yStart + (buttonHeight + gap) * 2, buttonWidth, buttonHeight);
        godModeButton.setBounds(centerX, yStart + (buttonHeight + gap) * 3, buttonWidth, buttonHeight);
        specialButton.setBounds(centerX, yStart + (buttonHeight + gap) * 4, buttonWidth, buttonHeight);
    }

    private void loadCustomFont() {
        String[] candidates = new String[] {
            "font/Sixtyfour/Sixtyfour-Regular-VariableFont_BLED,SCAN.ttf",
            "Sixtyfour-Regular-VariableFont_BLED,SCAN.ttf",
            "font/Sixtyfour-Regular.ttf"
        };
        for (String p : candidates) {
            File f = new File(p);
            if (f.exists()) {
                try {
                    customFont = Font.createFont(Font.TRUETYPE_FONT, f);
                    System.out.println("Loaded Sixtyfour font from: " + f.getAbsolutePath());
                    return;
                } catch (FontFormatException | IOException ex) {
                    LOGGER.log(Level.WARNING, "Failed to load Sixtyfour font from {0}: {1}", new Object[]{f.getAbsolutePath(), ex.getMessage()});
                }
            }
        }
        System.out.println("Sixtyfour font not found locally — falling back to system fonts.");
    }

    private Font getFont(float size, int style) {
        if (customFont != null) {
            try {
                return customFont.deriveFont(style, size);
            } catch (Exception ex) {
            }
        }
        return new Font(Font.SANS_SERIF, style, Math.max(1, Math.round(size)));
    }

    private void drawBackground(Graphics2D g2d) {
        GradientPaint gradient = new GradientPaint(
            0, 0, new Color(0, 0, 20),
            0, 592, new Color(20, 0, 40)
        );
        g2d.setPaint(gradient);
        g2d.fillRect(1, 1, 692, 592);

        g2d.setColor(new Color(255, 255, 255, 15));
        int gridSize = 30;
        for (int x = 0; x < 692; x += gridSize) {
            g2d.drawLine(x, 0, x, 592);
        }
        for (int y = 0; y < 592; y += gridSize) {
            g2d.drawLine(0, y, 692, y);
        }

        g2d.setColor(new Color(255, 255, 255, 40));
        for (int i = 0; i < PARTICLE_COUNT; i++) {
            particles[i].y += particleSpeeds[i];
            if (particles[i].y > 592) {
                particles[i].y = 0;
                particles[i].x = random.nextInt(692);
            }
            g2d.fillOval(particles[i].x, particles[i].y, 3, 3);
        }
    }

    @Override
    public void paint(Graphics g) {
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        
        // Draw background
        drawBackground(g2d);

        if (null != gameState) switch (gameState) {
            case MENU -> {
                drawMenu((Graphics2D) g);
                return;
            }
            case DIFFICULTY -> {
                drawDifficultyScreen((Graphics2D) g);
                return;
            }
            case MISSIONS -> {
                drawMissionsScreen((Graphics2D) g);
                return;
            }
            case INSTRUCTIONS -> {
                drawTextScreen((Graphics2D) g, "Instructions", instructions);
                return;
            }
            case ABOUT -> {
                drawTextScreen((Graphics2D) g, "About", about);
                return;
            }
            default -> {
            }
        }

        // Borders
        g.setColor(Color.white);
        g.fillRect(0, 0, 3, 592);
        g.fillRect(0, 0, 692, 3);
        g.fillRect(691, 0, 3, 592);

    g2d.setFont(getFont(11f, Font.BOLD));

        String scoreText = "Score: " + score;
        FontMetrics scoreFm = g2d.getFontMetrics();
        int scoreX = getWidth() - scoreFm.stringWidth(scoreText) - 20;  // 20px from right edge
        g2d.setPaint(Color.WHITE);
        g2d.setColor(Color.WHITE);
        g2d.drawString(scoreText, scoreX, 30);

        String levelText = "Level: " + level;
        FontMetrics levelFm = g2d.getFontMetrics();
        int levelX = (getWidth() - levelFm.stringWidth(levelText)) / 2;
        g2d.setPaint(Color.WHITE);
        g2d.setColor(Color.WHITE);
        g2d.drawString(levelText, levelX, 30);

        int dia = 14;
        int spacing = 6;
        int startX = 20;
        int centerY = 20;
        int topY = centerY - dia / 2;
        for (int i = 0; i < maxLives; i++) {
            int x = startX + i * (dia + spacing);
            if (i < lives) {
                g.fillOval(x, topY, dia, dia);
            } else {
                g.drawOval(x, topY, dia, dia);
            }
        }

        map.draw((Graphics2D) g);

    g.setColor(Color.white);
    g.fillRect(playerX, 550, map.paddleWidth, 8);

    g.setColor(Color.white);
    g.fillOval(ballPosX, ballPosY, 20, 20);

        for (PowerUp p : powerUps) {
            g.setColor(p.color);
            g.fillRect(p.x, p.y, 20, 10);
        }

        if (totalBricks <= 0) {
            play = false;
            ballDirX = ballDirY = 0;
            g.setColor(Color.WHITE);
            g.setFont(getFont(17f, Font.BOLD));
            String levelCompleteMsg = "Level " + level + " Complete!";
            FontMetrics fm = g.getFontMetrics();
            int msgX = (getWidth() - fm.stringWidth(levelCompleteMsg)) / 2;
            g.drawString(levelCompleteMsg, msgX, 300);
            g.setFont(getFont(10f, Font.PLAIN));
            String nextLevelMsg = "Press Enter for Next Level";
            int nextMsgX = (getWidth() - g.getFontMetrics().stringWidth(nextLevelMsg)) / 2;
            g.drawString(nextLevelMsg, nextMsgX, 350);
        }

        if (lives <= 0) {
            play = false;
            ballDirX = ballDirY = 0;

            g.setColor(Color.WHITE);
            g.setFont(getFont(17f, Font.BOLD));
            String gameOverMsg = "Game Over, Score: " + score;
            FontMetrics fm = g.getFontMetrics();
            int msgX = (getWidth() - fm.stringWidth(gameOverMsg)) / 2;
            g.drawString(gameOverMsg, msgX, 300);
            g.setFont(getFont(10f, Font.PLAIN));
            String restartMsg = "Press Enter to Restart";
            int restartMsgX = (getWidth() - g.getFontMetrics().stringWidth(restartMsg)) / 2;
            g.drawString(restartMsg, restartMsgX, 350);
        }

        drawSmallPauseButton((Graphics2D) g);

        if (gameState == GameState.PAUSED) {
            drawPauseOverlay((Graphics2D) g);
        }

        g.dispose();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        timer.start();
        
        repaint();

        if (play) {
            Rectangle ballRect = new Rectangle(ballPosX, ballPosY, 20, 20);
            Rectangle paddleRect = new Rectangle(playerX, 550, map.paddleWidth, 8);

            if (ballRect.intersects(paddleRect)) {
                ballDirY = -ballDirY;
                ballOnPaddle = false;
            }

            Iterator<PowerUp> iter = powerUps.iterator();
            while (iter.hasNext()) {
                PowerUp p = iter.next();
                p.y += 2;
                if (p.y > 600) iter.remove();
                if (new Rectangle(p.x, p.y, 20, 10).intersects(paddleRect)) {
                    switch (p.type) {
                        case WIDE -> map.paddleWidth += 30;
                        case FASTBALL -> {
                            ballDirX *= 1.5;
                            ballDirY *= 1.5;
                        }
                        case LIFE -> lives++;
                    }
                    iter.remove();
                }
            }

            A:
            for (int i = 0; i < map.map.length; i++) {
                for (int j = 0; j < map.map[0].length; j++) {
                    if (map.map[i][j] > 0) {
                        int brickX = j * map.brickWidth + 80;
                        int brickY = i * map.brickHeight + 50;
                        int brickWidth = map.brickWidth;
                        int brickHeight = map.brickHeight;

                        Rectangle brickRect = new Rectangle(brickX, brickY , brickWidth, brickHeight);

                        if (ballRect.intersects(brickRect)) {
                            map.setBrickValue(0, i, j);
                            totalBricks--;
                            score += 5;

                            if (new Random().nextInt(100) < 15) {
                                powerUps.add(new PowerUp(brickX + brickWidth / 2, brickY + brickHeight / 2));
                            }

                            if (ballPosX + 19 <= brickRect.x || ballPosX + 1 >= brickRect.x + brickRect.width) {
                                ballDirX = -ballDirX;
                            } else {
                                ballDirY = -ballDirY;
                            }
                            break A;
                        }
                    }
                }
            }

            if (ballOnPaddle) {
                ballPosY = 550 - 20;
                ballPosX = playerX + map.paddleWidth / 2 - 10;
            } else {
                ballPosX += ballDirX;
                ballPosY += ballDirY;
            }

            if (ballPosX < 0) ballDirX = -ballDirX;
            if (ballPosY < 0) ballDirY = -ballDirY;
            if (ballPosX > 670) ballDirX = -ballDirX;

            if (ballPosY > 570) {
                lives--;
                if (lives > 0) {
                    resetBall();
                }
                play = false;
            }
        }

        repaint();
    }

    private void resetBall() {
        
        ballPosX = playerX + map.paddleWidth / 2 - 10;
        ballPosY = 550 - 20;
        ballDirX = 0;
        ballDirY = 0;
        ballOnPaddle = true;
    }

    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            if (gameState == GameState.DIFFICULTY || gameState == GameState.INSTRUCTIONS || gameState == GameState.ABOUT) {
                gameState = GameState.MENU;
                return;
            }
        }
        
        if (e.getKeyCode() == KeyEvent.VK_P) {
            if (gameState == GameState.PLAYING) {
                gameState = GameState.PAUSED;
                play = false;
                repaint();
                return;
            } else if (gameState == GameState.PAUSED) {
                gameState = GameState.PLAYING;
                play = true;
                repaint();
                return;
            }
        }

        if (gameState != GameState.PLAYING) {
            return;
        }

        if (e.getKeyCode() == KeyEvent.VK_RIGHT) {
            if (playerX >= 600) playerX = 600;
            else moveRight();
        }
        if (e.getKeyCode() == KeyEvent.VK_LEFT) {
            if (playerX < 10) playerX = 10;
            else moveLeft();
        }
        if (e.getKeyCode() == KeyEvent.VK_UP) {
            if (ballOnPaddle) {
                ballDirX = -1;
                ballDirY = -2;
                ballOnPaddle = false;
                play = true;
            }
        }
        if (e.getKeyCode() == KeyEvent.VK_ENTER) {
            if (ballOnPaddle) {
                ballDirX = -1;
                ballDirY = -2;
                ballOnPaddle = false;
                play = true;
            } else if (!play) {
                if (lives <= 0) {
                    lives = 5;
                    level = 1;
                    score = 0;
                    map = new MapGenerator(4, 7);
                    totalBricks = 4 * 7;
                } else if (totalBricks <= 0) {
                    level++;
                    map = new MapGenerator(4 + level, 7);
                    totalBricks = (4 + level) * 7;
                    lives = maxLives;
                    delay = Math.max(2, delay - 1);
                }
                resetBall();
                play = true;
                repaint();
            }
        }
    }

    public void moveRight() {
        play = true;
        playerX += 20;
    }

    public void moveLeft() {
        play = true;
        playerX -= 20;
    }

    @Override
    public void keyReleased(KeyEvent e) {}
    @Override
    public void keyTyped(KeyEvent e) {}

    private void drawMenu(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        
        FontMetrics fm;
        int centerX = getWidth() / 2;
        int titleY = 160; 
        
    g.setFont(getFont(46f, Font.BOLD));
        fm = g.getFontMetrics();
        String titleBlock = "Block";
        String titleBreaker = "Breaker";
        int fullWidth = fm.stringWidth(titleBlock + " " + titleBreaker);
        int blockX = centerX - fullWidth/2;
        int breakerX = blockX + fm.stringWidth(titleBlock + " ");
        
        GradientPaint gradientBlock = new GradientPaint(
            blockX, titleY - 50, new Color(255, 20, 147), 
            blockX, titleY, new Color(199, 21, 133)       
        );
        
        for (int i = 4; i >= 0; i--) {
            g.setColor(new Color(255, 105, 180, 50 - i * 10));  
            g.drawString(titleBlock, blockX-i, titleY-i);
            g.drawString(titleBlock, blockX+i, titleY+i);
        }
        g.setPaint(gradientBlock);
        g.drawString(titleBlock, blockX, titleY);
        
        GradientPaint gradientBreak = new GradientPaint(
            breakerX, titleY - 50, new Color(128, 0, 128),  
            breakerX, titleY, new Color(25, 25, 112)          
        );
        
        for (int i = 4; i >= 0; i--) {
            g.setColor(new Color(230, 190, 255, 50 - i * 10));
            g.drawString(titleBreaker, breakerX-i, titleY-i);
            g.drawString(titleBreaker, breakerX+i, titleY+i);
        }
        g.setPaint(gradientBreak);
        g.drawString(titleBreaker, breakerX, titleY);
        
    g.setFont(getFont(21f, Font.BOLD));
        String subtitle = "Adventure puzzle master";
        fm = g.getFontMetrics();
        int subtitleX = centerX - fm.stringWidth(subtitle)/2;
        int subtitleY = titleY + 50;  
        
        char[] letters = subtitle.toCharArray();
        int x = subtitleX;
        Color[] colors = {
            new Color(255, 105, 180),  // Pink
            new Color(147, 112, 219),  // Purple
            new Color(100, 149, 237),  // Blue
            new Color(255, 105, 180)   // Pink
        };
        
        for (int i = 0; i < letters.length; i++) {
            int letterY = subtitleY + (int)(Math.sin(i * 0.5) * 4);
            
            Color letterColor = colors[i % colors.length];
            for (int glow = 3; glow >= 0; glow--) {
                g.setColor(new Color(
                    letterColor.getRed(),
                    letterColor.getGreen(),
                    letterColor.getBlue(),
                    50 - glow * 10
                ));
                g.drawString(String.valueOf(letters[i]), x - glow, letterY - glow);
                g.drawString(String.valueOf(letters[i]), x + glow, letterY + glow);
            }
            
            g.setColor(letterColor);
            g.drawString(String.valueOf(letters[i]), x, letterY);
            
            x += fm.charWidth(letters[i]);
        }
        
        drawButton(g, startButton, "Start Game");
        drawButton(g, instructionsButton, "Instructions");
        drawButton(g, aboutButton, "About");
    }
    
    private void drawButton(Graphics2D g, Rectangle button, String text) {
        for (int i = 6; i >= 0; i--) {
            g.setColor(new Color(199, 21, 133, 25 - i * 3));  
            g.fillRoundRect(button.x - i, button.y - i, 
                          button.width + 2*i, button.height + 2*i, 
                          45, 45);
        }
        
        Color a = new Color(199, 21, 133);
        Color b = new Color(128, 0, 128);
        if (button.equals(hoveredButton)) {
            a = a.brighter();
            b = b.brighter();
        }
        GradientPaint buttonGradient = new GradientPaint(
            button.x, button.y, a,     
            button.x, button.y + button.height, b 
        );
        g.setPaint(buttonGradient);
        g.fillRoundRect(button.x, button.y, button.width, button.height, 45, 45);
        
        g.setColor(new Color(255, 182, 193, 40));  
        g.fillRoundRect(button.x, button.y, button.width, button.height/2, 45, 45);
        
    g.setFont(getFont(19f, Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        int textX = button.x + (button.width - fm.stringWidth(text)) / 2;
        int textY = button.y + (button.height + fm.getAscent() - fm.getDescent()) / 2;
        
        g.setColor(new Color(0, 0, 0, 100));
        g.drawString(text, textX + 1, textY + 1);
        
        g.setColor(Color.WHITE);
        g.drawString(text, textX, textY);
    }
    
    private void drawDifficultyScreen(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int topMargin = 60;
        int contentWidth = getWidth() - 40;

        g.setFont(getFont(28f, Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        String title = "Select Difficulty";
        int panelWidth = getWidth();
        int titleX = (panelWidth - fm.stringWidth(title)) / 2;
        int titleY = topMargin;

        for (int i = 3; i >= 0; i--) {
            g.setColor(new Color(199, 21, 133, Math.max(0, 50 - i * 10)));
            g.drawString(title, titleX - i, titleY - i);
            g.drawString(title, titleX + i, titleY + i);
        }
        
        GradientPaint titleGradient = new GradientPaint(
            titleX, titleY - 24, new Color(255, 20, 147),
            titleX, titleY + 6, new Color(199, 21, 133)
        );
        g.setPaint(titleGradient);
        g.drawString(title, titleX, titleY);

        int buttonWidth = Math.min(360, contentWidth);
        int buttonHeight = 48;
        int gap = 14;
        int yStart = titleY + 50;
        int centerX = (getWidth() - buttonWidth) / 2;

        Rectangle rEasy = new Rectangle(centerX, yStart, buttonWidth, buttonHeight);
        Rectangle rMedium = new Rectangle(centerX, yStart + (buttonHeight + gap) * 1, buttonWidth, buttonHeight);
        Rectangle rHard = new Rectangle(centerX, yStart + (buttonHeight + gap) * 2, buttonWidth, buttonHeight);
        Rectangle rGod = new Rectangle(centerX, yStart + (buttonHeight + gap) * 3, buttonWidth, buttonHeight);
        Rectangle rSpecial = new Rectangle(centerX, yStart + (buttonHeight + gap) * 4, buttonWidth, buttonHeight);

        drawDifficultyButton(g, rEasy, "EASY", new Color(0, 200, 0));
        drawDifficultyButton(g, rMedium, "MEDIUM", new Color(255, 200, 0));
        drawDifficultyButton(g, rHard, "HARD", new Color(255, 100, 0));
        drawDifficultyButton(g, rGod, "GOD MODE", new Color(200, 0, 200));
        drawDifficultyButton(g, rSpecial, "SPECIAL", new Color(255, 0, 100));

        g.setFont(getFont(11f, Font.PLAIN));
        g.setColor(Color.WHITE);
        String instruction = "Press ESC to return to menu";
        fm = g.getFontMetrics();
        int instX = (getWidth() - fm.stringWidth(instruction)) / 2;
        int instY = getHeight() - 30;
        g.drawString(instruction, instX, instY);
    }

    private void drawDifficultyButton(Graphics2D g, Rectangle button, String text, Color accentColor) {
        for (int i = 6; i >= 0; i--) {
            Color glow = new Color(accentColor.getRed(), accentColor.getGreen(), accentColor.getBlue(), Math.max(0,25 - i * 3));
            if (button.equals(hoveredButton)) glow = glow.brighter();
            g.setColor(glow);
            g.fillRoundRect(button.x - i, button.y - i, 
                          button.width + 2*i, button.height + 2*i, 
                          15, 15);
        }
        
        Color top = new Color(100,100,100);
        Color bot = accentColor;
        if (button.equals(hoveredButton)) { top = top.brighter(); bot = bot.brighter(); }
        GradientPaint buttonGradient = new GradientPaint(
            button.x, button.y, top,
            button.x, button.y + button.height, bot
        );
        g.setPaint(buttonGradient);
        g.fillRoundRect(button.x, button.y, button.width, button.height, 12, 12);
        
        g.setColor(new Color(255, 255, 255, 40));
        g.fillRoundRect(button.x, button.y, button.width, button.height/2, 12, 12);
        
        g.setFont(getFont(12f, Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        int textX = button.x + (button.width - fm.stringWidth(text)) / 2;
        int textY = button.y + (button.height + fm.getAscent() - fm.getDescent()) / 2;
        
        g.setColor(new Color(0, 0, 0, 100));
        g.drawString(text, textX + 1, textY + 1);
        
        g.setColor(Color.WHITE);
        g.drawString(text, textX, textY);
    }
    
    private void drawTextScreen(Graphics2D g, String title, String content) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        
    g.setFont(getFont(24f, Font.BOLD));
        FontMetrics fm = g.getFontMetrics();
        int titleX = (getWidth() - fm.stringWidth(title)) / 2;
        int titleY = 100;
        
        for (int i = 3; i >= 0; i--) {
            g.setColor(new Color(199, 21, 133, 50 - i * 10));
            g.drawString(title, titleX - i, titleY - i);
            g.drawString(title, titleX + i, titleY + i);
        }
        
        GradientPaint titleGradient = new GradientPaint(
            titleX, titleY - 30, new Color(255, 20, 147),
            titleX, titleY, new Color(199, 21, 133)
        );
        g.setPaint(titleGradient);
        g.drawString(title, titleX, titleY);
        
        g.setStroke(new BasicStroke(2));
        int lineY = titleY + 20;
        g.drawLine(titleX, lineY, titleX + fm.stringWidth(title), lineY);
        
    g.setFont(getFont(16f, Font.PLAIN));
        String[] lines = content.split("\n");
        int y = 170;  
        int leftMargin = 150;  
        
        for (String line : lines) {
            if (line.isEmpty()) {
                y += 25; 
                continue;
            }
            
            if (line.contains("ESC")) {
                continue;
            }
            
            g.setColor(new Color(186, 85, 211));
            g.fillOval(leftMargin - 25, y - 8, 10, 10);
            
            GradientPaint textGradient = new GradientPaint(
                leftMargin, y - 20, Color.WHITE,
                leftMargin, y, new Color(230, 230, 255)
            );
            g.setPaint(textGradient);
            g.drawString(line, leftMargin, y);
            
            y += 32; 
        }
        
    String escText = "Press ESC to return to menu";
    g.setFont(getFont(9f, Font.BOLD));
        fm = g.getFontMetrics();
        int padding = 20;
        int escX = getWidth() - fm.stringWidth(escText) - padding;
        int escY = getHeight() - padding;
        
        for (int i = 2; i >= 0; i--) {
            g.setColor(new Color(128, 0, 128, 40 - i * 10));
            g.drawString(escText, escX - i, escY - i);
            g.drawString(escText, escX + i, escY + i);
        }
        g.setColor(new Color(230, 230, 255));
        g.drawString(escText, escX, escY);
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        Point p = e.getPoint();
        if (gameState == GameState.MENU) {
            if (startButton.contains(p)) {
                gameState = GameState.DIFFICULTY;
            } else if (instructionsButton.contains(p)) {
                gameState = GameState.INSTRUCTIONS;
            } else if (aboutButton.contains(p)) {
                gameState = GameState.ABOUT;
            }
        } else if (gameState == GameState.DIFFICULTY) {
            updateDifficultyButtonBounds();
            if (easyButton.contains(p)) {
                difficulty = Difficulty.EASY;
                gameState = GameState.MISSIONS;
            } else if (mediumButton.contains(p)) {
                difficulty = Difficulty.MEDIUM;
                gameState = GameState.MISSIONS;
            } else if (hardButton.contains(p)) {
                difficulty = Difficulty.HARD;
                gameState = GameState.MISSIONS;
            } else if (godModeButton.contains(p)) {
                difficulty = Difficulty.GOD_MODE;
                gameState = GameState.MISSIONS;
            } else if (specialButton.contains(p)) {
                difficulty = Difficulty.SPECIAL;
                gameState = GameState.MISSIONS;
            }
        } else if (gameState == GameState.PLAYING) {
            // Click on pause button
            if (pauseButton.contains(p)) {
                gameState = GameState.PAUSED;
                play = false;
            }
        } else if (gameState == GameState.PAUSED) {
            updatePauseMenuBounds();
            if (resumeButton.contains(p)) {
                gameState = GameState.PLAYING;
                play = true;
            } else if (restartButton.contains(p)) {
                resetGame();
                gameState = GameState.PLAYING;
            } else if (backToMenuButton.contains(p)) {
                gameState = GameState.MENU;
            } else if (musicButton.contains(p)) {
                musicOn = !musicOn;
            }
        } else if (gameState == GameState.MISSIONS) {
            updateMissionBounds();
            if (missionStartButton.contains(p)) {
                resetGame();
                gameState = GameState.PLAYING;
            } else if (missionBackButton.contains(p)) {
                gameState = GameState.MENU;
            }
        }
    }

    @Override
    public void mousePressed(MouseEvent e) {}

    @Override
    public void mouseReleased(MouseEvent e) {}

    @Override
    public void mouseEntered(MouseEvent e) {}

    @Override
    public void mouseExited(MouseEvent e) {
        hoveredButton = null;
        repaint();
    }

    private void updatePauseMenuBounds() {
        int panelW = Math.min(460, getWidth() - 120);
        int panelH = 260;
        int panelX = (getWidth() - panelW) / 2;
        int panelY = (getHeight() - panelH) / 2;

        int btnW = panelW - 80;
        int btnH = 44;
        int cx = panelX + 40;
        int y = panelY + 60;

        resumeButton.setBounds(cx, y, btnW, btnH);
        restartButton.setBounds(cx, y + (btnH + 12) * 1, btnW, btnH);
        backToMenuButton.setBounds(cx, y + (btnH + 12) * 2, btnW, btnH);
        musicButton.setBounds(cx, y + (btnH + 12) * 3, btnW/2 - 8, btnH);
    }

    private void drawSmallPauseButton(Graphics2D g) {
        int x = pauseButton.x;
        int y = pauseButton.y;
        int w = pauseButton.width;
        int h = pauseButton.height;
        g.setColor(new Color(0,0,0,120));
        g.fillRoundRect(x, y, w, h, 8, 8);
        g.setColor(Color.WHITE);
        int barW = 6, barH = 16;
        int gap = 6;
        int bx = x + (w - (barW*2 + gap)) / 2;
        int by = y + (h - barH) / 2;
        g.fillRoundRect(bx, by, barW, barH, 3, 3);
        g.fillRoundRect(bx + barW + gap, by, barW, barH, 3, 3);

        if (hoveredButton == pauseButton) {
            g.setColor(new Color(255,255,255,30));
            g.fillRoundRect(x-4, y-4, w+8, h+8, 10, 10);
        }
    }

    private void drawPauseOverlay(Graphics2D g) {
        g.setColor(new Color(0,0,0,160));
        g.fillRect(0,0,getWidth(), getHeight());

        int panelW = Math.min(460, getWidth() - 120);
        int panelH = 260;
        int panelX = (getWidth() - panelW) / 2;
        int panelY = (getHeight() - panelH) / 2;

        g.setColor(new Color(25, 20, 45, 240));
        g.fillRoundRect(panelX, panelY, panelW, panelH, 18, 18);

        g.setFont(getFont(22f, Font.BOLD));
        g.setColor(new Color(255, 215, 255));
        String t = "Paused";
        int tx = panelX + (panelW - g.getFontMetrics().stringWidth(t)) / 2;
        g.drawString(t, tx, panelY + 36);

        updatePauseMenuBounds();
        drawButton(g, resumeButton, "Resume");
        drawButton(g, restartButton, "Restart Level");
        drawButton(g, backToMenuButton, "Back To Menu");

        drawDifficultyButton(g, musicButton, musicOn ? "Music: ON" : "Music: OFF", new Color(120,120,255));
    }

    private int[] getStarThresholds() {
        int base = Math.max(500, totalBricks * 30);
        return new int[] { base, base * 2, base * 3 };
    }

    private void updateMissionBounds() {
        int panelW = Math.min(540, getWidth() - 80);
        int panelH = 320;
        int panelX = (getWidth() - panelW) / 2;
        int panelY = (getHeight() - panelH) / 2;

        int btnW = panelW - 120;
        int btnH = 48;
        int cx = panelX + 60;
        int y = panelY + panelH - 90;

        missionStartButton.setBounds(cx, y, btnW, btnH);
        missionBackButton.setBounds(cx, y + btnH + 12, btnW, btnH);
    }

    private void drawMissionsScreen(Graphics2D g) {
        // Backdrop
        g.setColor(new Color(0,0,0,180));
        g.fillRect(0,0,getWidth(), getHeight());

        int panelW = Math.min(540, getWidth() - 80);
        int panelH = 320;
        int panelX = (getWidth() - panelW) / 2;
        int panelY = (getHeight() - panelH) / 2;

        g.setColor(new Color(30, 22, 50, 240));
        g.fillRoundRect(panelX, panelY, panelW, panelH, 16, 16);

        g.setFont(getFont(22f, Font.BOLD));
        g.setColor(new Color(230, 230, 255));
        String title = "Missions & Goals";
        int tx = panelX + (panelW - g.getFontMetrics().stringWidth(title)) / 2;
        g.drawString(title, tx, panelY + 40);

        g.setFont(getFont(14f, Font.PLAIN));
        g.setColor(new Color(220,220,255));
        int left = panelX + 36;
        int y = panelY + 80;
        int[] th = getStarThresholds();
        g.drawString("Reach points to earn stars and unlock bonuses:", left, y);
        g.drawString("- 1★: " + th[0] + " points", left + 6, y + 30);
        g.drawString("- 2★: " + th[1] + " points", left + 6, y + 58);
        g.drawString("- 3★: " + th[2] + " points", left + 6, y + 86);

        g.setFont(getFont(11f, Font.ITALIC));
        g.setColor(new Color(200,200,220));
        g.drawString("Collect power-ups and clear levels fast to earn more points.", left, y + 120);

        updateMissionBounds();
        drawButton(g, missionStartButton, "Start Game");
        drawButton(g, missionBackButton, "Back To Menu");
    }


    @Override
    public void mouseMoved(MouseEvent e) {
        Point p = e.getPoint();
        Rectangle prev = hoveredButton;
        hoveredButton = null;
        if (gameState == GameState.MENU) {
            if (startButton.contains(p)) hoveredButton = startButton;
            else if (instructionsButton.contains(p)) hoveredButton = instructionsButton;
            else if (aboutButton.contains(p)) hoveredButton = aboutButton;
        } else if (gameState == GameState.DIFFICULTY) {
            updateDifficultyButtonBounds();
            if (easyButton.contains(p)) hoveredButton = easyButton;
            else if (mediumButton.contains(p)) hoveredButton = mediumButton;
            else if (hardButton.contains(p)) hoveredButton = hardButton;
            else if (godModeButton.contains(p)) hoveredButton = godModeButton;
            else if (specialButton.contains(p)) hoveredButton = specialButton;
        } else if (gameState == GameState.MISSIONS) {
            updateMissionBounds();
            if (missionStartButton.contains(p)) hoveredButton = missionStartButton;
            else if (missionBackButton.contains(p)) hoveredButton = missionBackButton;
        } else if (gameState == GameState.PLAYING) {
            if (pauseButton.contains(p)) hoveredButton = pauseButton;
        } else if (gameState == GameState.PAUSED) {
            updatePauseMenuBounds();
            if (resumeButton.contains(p)) hoveredButton = resumeButton;
            else if (restartButton.contains(p)) hoveredButton = restartButton;
            else if (backToMenuButton.contains(p)) hoveredButton = backToMenuButton;
            else if (musicButton.contains(p)) hoveredButton = musicButton;
        }
        if (prev != hoveredButton) repaint();
    }

    @Override
    public void mouseDragged(MouseEvent e) {
    }

    private void resetGame() {
        lives = maxLives;
        level = 1;
        score = 0;
        map = new MapGenerator(4, 7);
        totalBricks = 4 * 7;
        resetBall();
        play = true;
    }

    public static void main(String[] args) {
        JFrame obj = new JFrame();
        BrickBreaker game = new BrickBreaker();
        obj.setBounds(10, 10, 700, 600);
        obj.setTitle("BrickX");
        obj.setResizable(false);
        obj.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        obj.add(game);
        obj.setVisible(true);
        game.initListeners();  
    }
}

class MapGenerator {
    public int[][] map;
    public int brickWidth;
    public int brickHeight;
    public int paddleWidth = 100;

    public MapGenerator(int row, int col) {
        map = new int[row][col];
        for (int[] map1 : map) {
            for (int j = 0; j < map1.length; j++) {
                map1[j] = 1;
            }
        }
        brickWidth = 540 / col;
        brickHeight = 150 / row;
    }

    public void draw(Graphics2D g) {
        for (int i = 0; i < map.length; i++) {
            for (int j = 0; j < map[0].length; j++) {
                if (map[i][j] > 0) {
                    g.setColor(new Color(186, 85, 211));  // Medium orchid
                    int bx = j * brickWidth + 80;
                    int by = i * brickHeight + 50;
                    int bw = brickWidth;
                    int bh = brickHeight;
                    int arc = Math.min(35, Math.min(bw, bh) / 4);
                    g.fillRoundRect(bx, by, bw, bh, arc, arc);
                    g.setStroke(new BasicStroke(2));
                    g.setColor(Color.white);
                    g.drawRoundRect(bx, by, bw, bh, arc, arc);
                }
            }
        }
    }

    public void setBrickValue(int value, int row, int col) {
        map[row][col] = value;
    }
}

class PowerUp {
    enum Type { WIDE, FASTBALL, LIFE }
    int x, y;
    Color color;
    Type type;

    public PowerUp(int x, int y) {
        this.x = x;
        this.y = y;
        Type[] types = Type.values();
        type = types[new Random().nextInt(types.length)];

        switch (type) {
            case WIDE -> color = Color.magenta;
            case FASTBALL -> color = Color.pink;
            case LIFE -> color = (new Color(0xB981CF));
        }
    }
}
