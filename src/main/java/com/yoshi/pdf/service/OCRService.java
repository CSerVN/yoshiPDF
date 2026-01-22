package com.yoshi.pdf.service;

import com.yoshi.pdf.utils.TesseractSetup;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.image.BufferedImage;
import java.io.File;

public class OCRService {
    private static final Logger log = LoggerFactory.getLogger(OCRService.class);
    private Tesseract tesseract;
    private String currentLanguage;
    private boolean isOperational = false;

    public OCRService() {
        try {
            tesseract = new Tesseract();
            tesseract.setDatapath(TesseractSetup.getDataPath());
            
            // Language Check
            File dataDir = new File(TesseractSetup.getDataPath());
            if (new File(dataDir, "vie.traineddata").exists()) {
                setLanguage("vie");
            } else {
                setLanguage("eng");
            }
            
            // Optimize
            tesseract.setPageSegMode(3);
            tesseract.setOcrEngineMode(1);
            
            isOperational = true;
            log.info("OCR Service initialized successfully.");
        } catch (UnsatisfiedLinkError e) {
            log.error("Missing Native Libraries (VC++ Redistributable)", e);
            isOperational = false;
        } catch (Exception e) {
            log.error("Failed to init Tesseract", e);
            isOperational = false;
        }
    }
    
    public boolean isOperational() { return isOperational; }

    public void setLanguage(String language) {
        if (!isOperational) return;
        tesseract.setLanguage(language);
        currentLanguage = language;
    }

    public String performOCR(BufferedImage image) throws TesseractException {
        if (!isOperational) throw new TesseractException("OCR Engine is not available.");
        if (image == null) throw new IllegalArgumentException("Image cannot be null");
        
        return tesseract.doOCR(image);
    }
}