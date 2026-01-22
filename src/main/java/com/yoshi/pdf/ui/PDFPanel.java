package com.yoshi.pdf.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;

public class PDFPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    
    private BufferedImage currentImage;
    private Rectangle selectionRect;
    private Point selectionStart;

    public PDFPanel() {
        setBackground(Color.DARK_GRAY);
        MouseAdapter mouseHandler = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                selectionStart = e.getPoint();
                selectionRect = null;
                repaint();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (selectionStart != null) {
                    int x = Math.min(selectionStart.x, e.getX());
                    int y = Math.min(selectionStart.y, e.getY());
                    int width = Math.abs(e.getX() - selectionStart.x);
                    int height = Math.abs(e.getY() - selectionStart.y);
                    selectionRect = new Rectangle(x, y, width, height);
                    repaint();
                }
            }
        };
        addMouseListener(mouseHandler);
        addMouseMotionListener(mouseHandler);
    }

    public void setImage(BufferedImage img) {
        this.currentImage = img;
        this.selectionRect = null;
        
        if (img != null) {
            setPreferredSize(new Dimension(img.getWidth(), img.getHeight()));
        }
        revalidate();
        repaint();
    }

    public Rectangle getSelectionRect() {
        return selectionRect;
    }

    public BufferedImage getCurrentImage() {
        return currentImage;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (currentImage != null) {
            g.drawImage(currentImage, 0, 0, this);
        }
        
        if (selectionRect != null) {
            Graphics2D g2d = (Graphics2D) g;
            g2d.setColor(new Color(0, 120, 215, 60));
            g2d.fill(selectionRect);
            g2d.setColor(new Color(0, 120, 215));
            g2d.setStroke(new BasicStroke(2));
            g2d.draw(selectionRect);
        }
    }
}