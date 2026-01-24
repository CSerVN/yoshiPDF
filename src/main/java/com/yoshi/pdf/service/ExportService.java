package com.yoshi.pdf.service;

import org.apache.poi.xwpf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

/**
 * Service for exporting extracted text to various formats
 */
public class ExportService {
    private static final Logger log = LoggerFactory.getLogger(ExportService.class);

    /**
     * Export text to a plain text file
     */
    public void exportToTxt(String content, File outputFile) throws IOException {
        try (PrintWriter writer = new PrintWriter(outputFile, "UTF-8")) {
            writer.write(content);
        }
        log.info("Exported to TXT: {}", outputFile.getAbsolutePath());
    }

    /**
     * Export text to a DOCX file using Apache POI
     */
    public void exportToDocx(String content, File outputFile) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            // Split content by paragraphs
            String[] paragraphs = content.split("\n\n|\r\n\r\n");
            
            for (String para : paragraphs) {
                if (para.trim().isEmpty()) continue;
                
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setAlignment(ParagraphAlignment.LEFT);
                
                XWPFRun run = paragraph.createRun();
                run.setText(para.trim());
                run.setFontSize(12);
                run.setFontFamily("Arial");
            }

            try (FileOutputStream out = new FileOutputStream(outputFile)) {
                document.write(out);
            }
        }
        log.info("Exported to DOCX: {}", outputFile.getAbsolutePath());
    }

    /**
     * Export multiple pages to a single DOCX file
     */
    public void exportPagesToDocx(List<String> pages, File outputFile) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            for (int i = 0; i < pages.size(); i++) {
                String pageContent = pages.get(i);
                
                // Add page number header
                XWPFParagraph header = document.createParagraph();
                header.setAlignment(ParagraphAlignment.CENTER);
                XWPFRun headerRun = header.createRun();
                headerRun.setText("--- Page " + (i + 1) + " ---");
                headerRun.setBold(true);
                headerRun.setFontSize(14);
                headerRun.addBreak();
                
                // Add content
                String[] paragraphs = pageContent.split("\n\n|\r\n\r\n");
                for (String para : paragraphs) {
                    if (para.trim().isEmpty()) continue;
                    
                    XWPFParagraph paragraph = document.createParagraph();
                    paragraph.setAlignment(ParagraphAlignment.LEFT);
                    
                    XWPFRun run = paragraph.createRun();
                    run.setText(para.trim());
                    run.setFontSize(12);
                    run.setFontFamily("Arial");
                }
                
                // Page break between pages (except last page)
                if (i < pages.size() - 1) {
                    XWPFParagraph pageBreak = document.createParagraph();
                    pageBreak.setPageBreak(true);
                }
            }

            try (FileOutputStream out = new FileOutputStream(outputFile)) {
                document.write(out);
            }
        }
        log.info("Exported {} pages to DOCX: {}", pages.size(), outputFile.getAbsolutePath());
    }

    public void exportToDocxWithFormatting(String content, File outputFile, 
                                           String fontFamily, int fontSize, 
                                           boolean includeDateHeader) throws IOException {
        try (XWPFDocument document = new XWPFDocument()) {
            
            // Optional date header
            if (includeDateHeader) {
                XWPFParagraph datePara = document.createParagraph();
                datePara.setAlignment(ParagraphAlignment.RIGHT);
                XWPFRun dateRun = datePara.createRun();
                dateRun.setText("Extracted on: " + new java.util.Date().toString());
                dateRun.setFontSize(10);
                dateRun.setItalic(true);
                dateRun.addBreak();
                dateRun.addBreak();
            }
            
            // Content
            String[] paragraphs = content.split("\n\n|\r\n\r\n");
            for (String para : paragraphs) {
                if (para.trim().isEmpty()) continue;
                
                XWPFParagraph paragraph = document.createParagraph();
                paragraph.setAlignment(ParagraphAlignment.LEFT);
                
                XWPFRun run = paragraph.createRun();
                run.setText(para.trim());
                run.setFontSize(fontSize);
                run.setFontFamily(fontFamily);
            }

            try (FileOutputStream out = new FileOutputStream(outputFile)) {
                document.write(out);
            }
        }
        log.info("Exported to DOCX with custom formatting: {}", outputFile.getAbsolutePath());
    }
}