/********************************************************
 Ammar Rafiqui & Rehan Jafar
 2021-02-02
 Assignment 3, Air Hockey
 A Game of Air Hockey that allows
 user to play different modes against another person
 ********************************************************/

package org.example;// File: src/main/java/airhockey/AirHockey.java

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.File;
import javax.sound.sampled.*;

public final class AirHockey {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameFrame frame = new GameFrame();
            frame.setVisible(true);
        });
    }
}

final class GameFrame extends JFrame {
    GameFrame() {
        super("Air Hockey!");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setResizable(false);
        setBackground(Color.BLACK);

        GamePanel panel = new GamePanel();
        setContentPane(panel);
        pack();
        setLocationRelativeTo(null);

        // Optionally start music; ignore errors if file missing.
        panel.startMusicAsync("backgroundMusic.wav");
    }
}

final class GamePanel extends JPanel implements KeyListener, ActionListener {
    // Dimensions
    private static final int WINDOW_WIDTH = 500;
    private static final int WINDOW_HEIGHT = 500;

    // Sizes
    private static final int PADDLE_DIAM = 40;
    private static final int PUCK_DIAM = 30;

    // Nets / center line
    private static final int TOP_GOAL_Y = 37;   // as in original drawing
    private static final int BOT_GOAL_Y = 487;  // as in original drawing
    private static final int RINK_MARGIN = 10;  // side walls

    // Physics
    private static final double PADDLE_SPEED = 7.5; // units per tick
    private static final double PUCK_SPEED_X0 = -2.0;
    private static final double PUCK_SPEED_Y0 = 3.5;
    private static final double FRICTION = 0.995; // tiny slow-down for puck realism

    // Score
    private int scoreP1 = 0; // Blue (top)
    private int scoreP2 = 0; // Red (bottom)
    private int scoreLimit = 100; // default until user changes

    // State
    private boolean started = false;

    // Positions (double precision for smoothness)
    private double rx = 225, ry = 365; // red paddle (bottom half)
    private double bx = 225, by = 95;  // blue paddle (top half)
    private double px = 225, py = 240; // puck

    // Velocities
    private double rvx = 0, rvy = 0; // red
    private double bvx = 0, bvy = 0; // blue
    private double pvx = PUCK_SPEED_X0, pvy = PUCK_SPEED_Y0; // puck

    // Timer
    private final Timer timer = new Timer(16, this); // ~60 FPS

    GamePanel() {
        setPreferredSize(new Dimension(WINDOW_WIDTH, WINDOW_HEIGHT));
        setBackground(Color.BLACK);
        setFocusable(true);
        requestFocusInWindow();
        addKeyListener(this);
        // Reset scores
        scoreP1 = 0;
        scoreP2 = 0;
        // Reset positions
        rx = 225; ry = 365;
        bx = 225; by = 95;
        px = 225; py = 240;
        // Reset velocities
        timer.start();
    }

    // === Input ===
    @Override public void keyTyped(KeyEvent e) {
        char c = e.getKeyChar();
        if (!started) {
            if (c == 'v') scoreLimit = 3;        // best of 3
            else if (c == 'b') scoreLimit = 5;   // best of 5
            else if (c == 'n') scoreLimit = 10;  // best of 10
            else if (c == 'm') System.exit(0);
        }
    }

    @Override public void keyPressed(KeyEvent e) {
        int code = e.getKeyCode();
        if (code == KeyEvent.VK_ENTER) {
            started = true;
            if (scoreLimit <= 0) scoreLimit = 100;
            return;
        }

        // Red (WASD)
        if (e.getKeyChar() == 'a') rvx = -PADDLE_SPEED;
        if (e.getKeyChar() == 'd') rvx =  PADDLE_SPEED;
        if (e.getKeyChar() == 'w') rvy = -PADDLE_SPEED;
        if (e.getKeyChar() == 's') rvy =  PADDLE_SPEED;

        // Blue (arrows)
        if (code == KeyEvent.VK_LEFT)  bvx = -PADDLE_SPEED;
        if (code == KeyEvent.VK_RIGHT) bvx =  PADDLE_SPEED;
        if (code == KeyEvent.VK_UP)    bvy = -PADDLE_SPEED;
        if (code == KeyEvent.VK_DOWN)  bvy =  PADDLE_SPEED;
    }

    @Override public void keyReleased(KeyEvent e) {
        int code = e.getKeyCode();

        // Red
        if (e.getKeyChar() == 'a' || e.getKeyChar() == 'd') rvx = 0;
        if (e.getKeyChar() == 'w' || e.getKeyChar() == 's') rvy = 0;

        // Blue
        if (code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT) bvx = 0;
        if (code == KeyEvent.VK_UP   || code == KeyEvent.VK_DOWN)  bvy = 0;
    }

    // === Game loop ===
    @Override public void actionPerformed(ActionEvent e) {
        if (started && !isGameOver()) {
            updatePaddles();
            updatePuck();
            checkCollisions();
        }
        repaint();
    }

    private boolean isGameOver() { return scoreP1 >= scoreLimit || scoreP2 >= scoreLimit; }

    private void updatePaddles() {
        // Red (bottom half only)
        rx += rvx; ry += rvy;
        rx = clamp(rx, RINK_MARGIN, WINDOW_WIDTH - RINK_MARGIN - PADDLE_DIAM);
        ry = clamp(ry, WINDOW_HEIGHT/2 + 1, WINDOW_HEIGHT - (PADDLE_DIAM + 15));

        // Blue (top half only)
        bx += bvx; by += bvy;
        bx = clamp(bx, RINK_MARGIN, WINDOW_WIDTH - RINK_MARGIN - PADDLE_DIAM);
        by = clamp(by, TOP_GOAL_Y - (PADDLE_DIAM - 1), WINDOW_HEIGHT/2 - PADDLE_DIAM);
    }

    private void updatePuck() {
        px += pvx; py += pvy;

        // Side walls
        if (px <= RINK_MARGIN) { px = RINK_MARGIN; pvx = -pvx; }
        if (px >= WINDOW_WIDTH - RINK_MARGIN - PUCK_DIAM) { px = WINDOW_WIDTH - RINK_MARGIN - PUCK_DIAM; pvx = -pvx; }

        // Top / Bottom goals: score
        if (py <= TOP_GOAL_Y - PUCK_DIAM/2.0) {
            scoreP2++; // Red scores on top goal
            resetAfterScore(-PUCK_SPEED_X0, Math.abs(PUCK_SPEED_Y0));
        } else if (py + PUCK_DIAM >= BOT_GOAL_Y + PUCK_DIAM/2.0) {
            scoreP1++; // Blue scores on bottom goal
            resetAfterScore(PUCK_SPEED_X0, -Math.abs(PUCK_SPEED_Y0));
        }

        // Tiny friction to stabilize motion
        pvx *= FRICTION; pvy *= FRICTION;
    }

    private void resetAfterScore(double vx, double vy) {
        px = (WINDOW_WIDTH - PUCK_DIAM) / 2.0;
        py = (WINDOW_HEIGHT - PUCK_DIAM) / 2.0;
        pvx = vx; pvy = vy;
    }

    private void checkCollisions() {
        // Circle-circle collisions (puck vs each paddle)
        collidePuckWithPaddle(bx, by); // blue
        collidePuckWithPaddle(rx, ry); // red
    }

    private void collidePuckWithPaddle(double paddlex, double paddley) {
        double pr = PADDLE_DIAM / 2.0;
        double rr = PUCK_DIAM / 2.0;
        double pcx = paddlex + pr, pcy = paddley + pr; // paddle center
        double ucx = px + rr, ucy = py + rr;           // puck center

        double nx = ucx - pcx;
        double ny = ucy - pcy;
        double dist2 = nx*nx + ny*ny;
        double minDist = pr + rr;

        if (dist2 <= minDist * minDist) {
            double dist = Math.max(Math.sqrt(dist2), 0.0001);
            // Normalize normal
            nx /= dist; ny /= dist;

            // Reflect puck velocity about normal (simple elastic)
            double dot = pvx * nx + pvy * ny;
            pvx = pvx - 2 * dot * nx;
            pvy = pvy - 2 * dot * ny;

            // Separate overlap to avoid sticking
            double overlap = (minDist - dist) + 0.5;
            px += nx * overlap;
            py += ny * overlap;

            // Add a little of paddle velocity to puck for feel
            double ax = (paddlex == bx ? bvx : rvx);
            double ay = (paddley == by ? bvy : rvy);
            pvx += ax * 0.5;
            pvy += ay * 0.5;
        }
    }

    // === Rendering ===
    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Center line
        g2.setColor(Color.WHITE);
        g2.drawLine(0, WINDOW_HEIGHT/2 + 5, WINDOW_WIDTH, WINDOW_HEIGHT/2 + 5);

        // Scores
        g2.setFont(new Font("Consolas", Font.PLAIN, 30));
        g2.drawString(String.valueOf(scoreP1), 50, (WINDOW_HEIGHT/2) - 85); // blue score (top)
        g2.drawString(String.valueOf(scoreP2), 50, (WINDOW_HEIGHT/2) + 85); // red score (bottom)

        // Puck
        g2.fillOval((int) Math.round(px), (int) Math.round(py), PUCK_DIAM, PUCK_DIAM);

        // Nets
        g2.setColor(Color.RED);
        g2.drawLine(WINDOW_WIDTH, BOT_GOAL_Y, 0, BOT_GOAL_Y);
        g2.setColor(Color.BLUE);
        g2.drawLine(WINDOW_WIDTH, TOP_GOAL_Y, 0, TOP_GOAL_Y);

        // Paddles
        g2.setColor(Color.RED);
        g2.fillOval((int) Math.round(rx), (int) Math.round(ry), PADDLE_DIAM, PADDLE_DIAM);
        g2.setColor(Color.BLUE);
        g2.fillOval((int) Math.round(bx), (int) Math.round(by), PADDLE_DIAM, PADDLE_DIAM);

        // Start / Help overlay
        if (!started) {
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Consolas", Font.PLAIN, 30));
            g2.drawString("Air Hockey", 170, 220);
            g2.drawString("Press Enter to Begin", 110, 330);

            g2.setFont(new Font("Consolas", Font.PLAIN, 13));
            g2.drawString("(Pressing Enter keeps score limit)", 130, 355);
            g2.drawString("Set score limit before starting:", 140, 420);
            g2.drawString("v: best of 3, b: best of 5, n: best of 10", 100, 440);
            g2.drawString("m: quit", 220, 460);
            g2.drawString("Current limit: " + scoreLimit, 185, 480);
        }

        // Win overlay
        if (isGameOver()) {
            g2.setFont(new Font("Consolas", Font.PLAIN, 30));
            if (scoreP1 >= scoreLimit) {
                g2.setColor(Color.BLUE);
                g2.drawString("PLAYER 1 WON!", 150, 240);
                g2.setColor(Color.RED);
                g2.drawString("PLAYER 2 LOST!", 150, 280);
            } else if (scoreP2 >= scoreLimit) {
                g2.setColor(Color.RED);
                g2.drawString("PLAYER 2 WON!", 150, 280);
                g2.setColor(Color.BLUE);
                g2.drawString("PLAYER 1 LOST!", 150, 240);
            }
            g2.setColor(Color.WHITE);
            g2.setFont(new Font("Consolas", Font.PLAIN, 16));
            g2.drawString("Press Enter to play again", 150, 310);
        }

        g2.dispose();
    }

    // === Utility ===
    private static double clamp(double v, double lo, double hi) { return Math.max(lo, Math.min(hi, v)); }

    // Music (optional)
    void startMusicAsync(String path) {
        new Thread(() -> {
            try {
                File f = new File(path);
                if (!f.exists()) return; // silent if missing
                try (AudioInputStream in = AudioSystem.getAudioInputStream(f)) {
                    Clip clip = AudioSystem.getClip();
                    clip.open(in);
                    clip.loop(Clip.LOOP_CONTINUOUSLY);
                    clip.start();
                }
            } catch (Exception ignored) {
                // Intentionally ignore; audio is optional
            }
        }, "music").start();
    }
}
