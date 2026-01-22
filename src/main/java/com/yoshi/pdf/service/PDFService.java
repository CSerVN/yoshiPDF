package com.yoshi.pdf.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class PDFService implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(PDFService.class);
    
    private PDDocument document;
    private PDFRenderer pdfRenderer;
    private File currentFile;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    
    // CACHE: Simple LRU Cache for rendered pages (Keep last 5 pages)
    private final Map<String, BufferedImage> pageCache = new LinkedHashMap<>(5, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > 5;
        }
    };

    public void loadDocument(File file) throws IOException {
        lock.writeLock().lock();
        try {
            if (document != null) {
                document.close();
                pageCache.clear(); // Clear cache on new doc
                log.info("Closed previous document");
            }
            
            document = PDDocument.load(file);
            pdfRenderer = new PDFRenderer(document);
            currentFile = file;
            
            log.info("Loaded PDF: {} ({} pages)", file.getName(), document.getNumberOfPages());
        } finally {
            lock.writeLock().unlock();
        }
    }

    public int getPageCount() {
        lock.readLock().lock();
        try {
            return (document == null) ? 0 : document.getNumberOfPages();
        } finally {
            lock.readLock().unlock();
        }
    }

    public BufferedImage renderPage(int pageIndex, float zoom) throws IOException {
        lock.readLock().lock();
        try {
            if (document == null) throw new IllegalStateException("No document loaded");
            if (pageIndex < 0 || pageIndex >= document.getNumberOfPages()) {
                throw new IllegalArgumentException("Invalid page index: " + pageIndex);
            }
            
            // Check Cache
            String cacheKey = pageIndex + "@" + zoom;
            if (pageCache.containsKey(cacheKey)) {
                return pageCache.get(cacheKey);
            }

            int dpi = (int) (72 * zoom);
            log.debug("Rendering page {} at {}dpi (zoom: {})", pageIndex, dpi, zoom);
            BufferedImage image = pdfRenderer.renderImageWithDPI(pageIndex, dpi);
            
            // Put into Cache
            pageCache.put(cacheKey, image);
            return image;
        } finally {
            lock.readLock().unlock();
        }
    }

    public String getTextInRegion(int pageIndex, Rectangle region, float zoom) throws IOException {
        lock.readLock().lock();
        try {
            if (document == null || region == null) return "";
            
            final Rectangle scaledRegion = new Rectangle(
                (int) (region.x / zoom),
                (int) (region.y / zoom),
                (int) (region.width / zoom),
                (int) (region.height / zoom)
            );

            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) throws IOException {
                    boolean intersect = false;
                    for (TextPosition pos : positions) {
                        // Check logic: center point of char inside rect
                        float centerX = pos.getX() + (pos.getWidth()/2);
                        float centerY = pos.getY() + (pos.getHeight()/2);
                        
                        if (scaledRegion.contains(centerX, centerY)) {
                            intersect = true;
                            break;
                        }
                    }
                    if (intersect) {
                        super.writeString(text, positions);
                    }
                }
            };
            
            stripper.setStartPage(pageIndex + 1);
            stripper.setEndPage(pageIndex + 1);
            return stripper.getText(document);
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<Integer> searchText(String query) throws IOException {
        lock.readLock().lock();
        try {
            List<Integer> pages = new ArrayList<>();
            if (document == null || query == null || query.isEmpty()) return pages;
            
            String lowerQuery = query.toLowerCase();
            PDFTextStripper stripper = new PDFTextStripper();
            
            for (int i = 0; i < document.getNumberOfPages(); i++) {
                stripper.setStartPage(i + 1);
                stripper.setEndPage(i + 1);
                String text = stripper.getText(document).toLowerCase();
                if (text.contains(lowerQuery)) {
                    pages.add(i);
                }
            }
            return pages;
        } finally {
            lock.readLock().unlock();
        }
    }

    public void splitPdf(File outputFile, int startPage, int endPage) throws IOException {
        lock.readLock().lock();
        try {
            if (document == null) throw new IllegalStateException("No document loaded");
            
            try (PDDocument newDoc = new PDDocument()) {
                for (int i = startPage; i <= endPage; i++) {
                    newDoc.addPage(document.getPage(i));
                }
                newDoc.save(outputFile);
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    public File getCurrentFile() { return currentFile; }
    
    public BufferedImage renderTwoPages(int leftPageIndex, float zoom) throws IOException {
        lock.readLock().lock();
        try {
            if (document == null) throw new IllegalStateException("No document loaded");

            BufferedImage leftImage = renderPage(leftPageIndex, zoom);
            
            BufferedImage rightImage = null;
            if (leftPageIndex + 1 < document.getNumberOfPages()) {
                rightImage = renderPage(leftPageIndex + 1, zoom);
            }

            int width = leftImage.getWidth() + (rightImage != null ? rightImage.getWidth() : 0);
            int height = leftImage.getHeight();
            if (rightImage != null) {
                height = Math.max(leftImage.getHeight(), rightImage.getHeight());
            }
            
            int gutter = 20; 
            if (rightImage != null) width += gutter;

            BufferedImage combined = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = combined.createGraphics();
            
            g.setColor(Color.DARK_GRAY);
            g.fillRect(0, 0, width, height);

            g.drawImage(leftImage, 0, 0, null);

            if (rightImage != null) {
                g.drawImage(rightImage, leftImage.getWidth() + gutter, 0, null);
                g.setColor(new Color(0, 0, 0, 50));
                g.drawLine(leftImage.getWidth() + gutter/2, 0, leftImage.getWidth() + gutter/2, height);
            }

            g.dispose();
            return combined;

        } finally {
            lock.readLock().unlock();
        }
    }
    @Override
    public void close() {
        lock.writeLock().lock();
        try {
            if (document != null) {
                document.close();
                document = null;
                pdfRenderer = null;
                pageCache.clear();
                log.info("PDF service closed");
            }
        } catch (IOException e) {
            log.error("Error closing document", e);
        } finally {
            lock.writeLock().unlock();
        }
    }
}