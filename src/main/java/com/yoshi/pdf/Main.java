package com.yoshi.pdf;

import com.yoshi.pdf.ui.MainWindow;
import com.yoshi.pdf.utils.TesseractSetup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            log.warn("Could not set system look and feel", e);
        }
        boolean ocrAvailable = TesseractSetup.checkAndSetup();
        if (!ocrAvailable) {
            log.warn("OCR setup failed or cancelled. OCR features will be disabled.");
        }

        SwingUtilities.invokeLater(() -> {
            try {
                MainWindow viewer = new MainWindow(ocrAvailable);
                viewer.setVisible(true);
                log.info("Application started successfully");
            } catch (Exception e) {
                log.error("Failed to start application", e);
                JOptionPane.showMessageDialog(null,
                    "Critical Error: " + e.getMessage(),
                    "Startup Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}