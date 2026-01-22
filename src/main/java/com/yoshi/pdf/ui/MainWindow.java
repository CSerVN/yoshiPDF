package com.yoshi.pdf.ui;

import com.yoshi.pdf.config.AppConfig;
import com.yoshi.pdf.service.OCRService;
import com.yoshi.pdf.service.PDFService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;

public class MainWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Logger log = LoggerFactory.getLogger(MainWindow.class);
    
    private final PDFService pdfService;
    private final OCRService ocrService;
    private final boolean ocrEnabled;

    // UI Components
    private PDFPanel pdfPanel;
    private JScrollPane scrollPane;
    private JLabel statusLabel;
    private JLabel pageLabel;
    private JTextField pageField;
    private JProgressBar progressBar;
    private JButton prevButton, nextButton, zoomInButton, zoomOutButton;
    
    // State
    private int currentPage = 0;
    private float zoomLevel = AppConfig.DEFAULT_ZOOM;
    private File lastDirectory;
    private SwingWorker<BufferedImage, Void> renderWorker; 
    private boolean isTwoPageView = true;
    
    public MainWindow(boolean ocrAvailable) {
        this.ocrEnabled = ocrAvailable;
        pdfService = new PDFService();
        ocrService = new OCRService();

        setupUI();
        setupKeyBindings();
        
        // Cleanup on close
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cleanup();
            }
        });
    }

    private void setupUI() {
        setTitle("Yoshi PDF");
        setSize(1400, 900);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        createMenuBar();
        createToolbar();
        createMainContent();
        createStatusBar();
        
        setLocationRelativeTo(null);
        updateUIState();
    }

    private void createMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        
        // File Menu
        JMenu fileMenu = new JMenu("File");
        fileMenu.setMnemonic(KeyEvent.VK_F);
        
        JMenuItem openItem = createMenuItem("Open PDF", KeyEvent.VK_O, 
            KeyStroke.getKeyStroke(KeyEvent.VK_O, InputEvent.CTRL_DOWN_MASK),
            e -> openFile());
        
        JMenuItem closeItem = createMenuItem("Close", KeyEvent.VK_C,
            KeyStroke.getKeyStroke(KeyEvent.VK_W, InputEvent.CTRL_DOWN_MASK),
            e -> closeDocument());
            
        JMenuItem exitItem = createMenuItem("Exit", KeyEvent.VK_X,
            KeyStroke.getKeyStroke(KeyEvent.VK_Q, InputEvent.CTRL_DOWN_MASK),
            e -> exitApplication());
            
        fileMenu.add(openItem);
        fileMenu.add(closeItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        // Tools Menu
        JMenu toolsMenu = new JMenu("Tools");
        toolsMenu.setMnemonic(KeyEvent.VK_T);
        
        JMenuItem splitItem = createMenuItem("Split PDF...", KeyEvent.VK_S,
            KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK),
            e -> splitPdf());
            
        JMenuItem ocrItem = createMenuItem("OCR Current Page", KeyEvent.VK_O,
            KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.CTRL_DOWN_MASK),
            e -> performOcr());
        ocrItem.setEnabled(ocrEnabled);
            
        JMenuItem extractItem = createMenuItem("Extract Selected Text", KeyEvent.VK_E,
            KeyStroke.getKeyStroke(KeyEvent.VK_E, InputEvent.CTRL_DOWN_MASK),
            e -> extractSelectedText());
            
        JMenuItem searchItem = createMenuItem("Search...", KeyEvent.VK_F,
            KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK),
            e -> showSearchDialog());
            
        toolsMenu.add(splitItem);
        toolsMenu.add(ocrItem);
        toolsMenu.add(extractItem);
        toolsMenu.addSeparator();
        toolsMenu.add(searchItem);

        // View Menu
        JMenu viewMenu = new JMenu("View");
        viewMenu.setMnemonic(KeyEvent.VK_V);
        
        JMenuItem zoomInItem = createMenuItem("Zoom In", KeyEvent.VK_I,
            KeyStroke.getKeyStroke(KeyEvent.VK_PLUS, InputEvent.CTRL_DOWN_MASK),
            e -> zoomIn());
            
        JMenuItem zoomOutItem = createMenuItem("Zoom Out", KeyEvent.VK_O,
            KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, InputEvent.CTRL_DOWN_MASK),
            e -> zoomOut());
            
        JMenuItem fitWidthItem = createMenuItem("Fit to Width", KeyEvent.VK_W,
            KeyStroke.getKeyStroke(KeyEvent.VK_0, InputEvent.CTRL_DOWN_MASK),
            e -> fitToWidth());
            
        JMenuItem actualSizeItem = createMenuItem("Actual Size", KeyEvent.VK_A,
            KeyStroke.getKeyStroke(KeyEvent.VK_1, InputEvent.CTRL_DOWN_MASK),
            e -> setZoom(1.0f));
            
        viewMenu.add(zoomInItem);
        viewMenu.add(zoomOutItem);
        viewMenu.addSeparator();
        viewMenu.add(fitWidthItem);
        viewMenu.add(actualSizeItem);

        menuBar.add(fileMenu);
        menuBar.add(toolsMenu);
        menuBar.add(viewMenu);
        
        setJMenuBar(menuBar);
    }

    private JMenuItem createMenuItem(String text, int mnemonic, KeyStroke accelerator, ActionListener listener) {
        JMenuItem item = new JMenuItem(text);
        item.setMnemonic(mnemonic);
        if (accelerator != null) {
            item.setAccelerator(accelerator);
        }
        item.addActionListener(listener);
        return item;
    }

    private void createToolbar() {
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 5));
        toolbar.setBorder(BorderFactory.createEtchedBorder());
        
        // File operations
        JButton openButton = new JButton("Open");
        openButton.setToolTipText("Open PDF (Ctrl+O)");
        openButton.addActionListener(e -> openFile());
        
        toolbar.add(openButton);
        toolbar.add(new JToolBar.Separator());
        
        // Navigation
        prevButton = new JButton("◀ Previous");
        prevButton.setToolTipText("Previous page (Left Arrow)");
        prevButton.addActionListener(e -> previousPage());
        
        pageField = new JTextField(4);
        pageField.setHorizontalAlignment(JTextField.CENTER);
        pageField.setToolTipText("Enter page number");
        pageField.addActionListener(e -> goToPage());
        pageLabel = new JLabel("/ 0");
        
        nextButton = new JButton("Next ▶");
        nextButton.setToolTipText("Next page (Right Arrow)");
        nextButton.addActionListener(e -> nextPage());
        
        toolbar.add(prevButton);
        toolbar.add(Box.createHorizontalStrut(5));
        toolbar.add(new JLabel("Page:"));
        toolbar.add(pageField);
        toolbar.add(pageLabel);
        toolbar.add(Box.createHorizontalStrut(5));
        toolbar.add(nextButton);
        toolbar.add(new JToolBar.Separator());
        // View mode
        JToggleButton viewModeBtn = new JToggleButton("📖 Book View");
        viewModeBtn.setSelected(isTwoPageView);
        viewModeBtn.addActionListener(e -> {
            isTwoPageView = viewModeBtn.isSelected();
            if (isTwoPageView && currentPage % 2 != 0) {
                currentPage--;
            }
            renderCurrentPage();
        });
        
        toolbar.add(new JToolBar.Separator());
        toolbar.add(viewModeBtn);
        // Zoom controls
        zoomOutButton = new JButton("🔍−");
        zoomOutButton.setToolTipText("Zoom out (Ctrl+-)");
        zoomOutButton.addActionListener(e -> zoomOut());
        
        JLabel zoomLabel = new JLabel("100%");
        zoomLabel.setPreferredSize(new Dimension(50, 20));
        zoomLabel.setHorizontalAlignment(SwingConstants.CENTER);
        
        zoomInButton = new JButton("🔍+");
        zoomInButton.setToolTipText("Zoom in (Ctrl++)");
        zoomInButton.addActionListener(e -> zoomIn());
        
        JButton fitButton = new JButton("Fit Width");
        fitButton.setToolTipText("Fit to width (Ctrl+0)");
        fitButton.addActionListener(e -> fitToWidth());
        
        toolbar.add(zoomOutButton);
        toolbar.add(zoomLabel);
        toolbar.add(zoomInButton);
        toolbar.add(Box.createHorizontalStrut(5));
        toolbar.add(fitButton);
        
        // Callback update zoom label for panel
        pdfPanel = new PDFPanel() {
            @Override
            public void setImage(BufferedImage img) {
                super.setImage(img);
                zoomLabel.setText(String.format("%.0f%%", zoomLevel * 100));
            }
        };
        
        add(toolbar, BorderLayout.NORTH);
    }

    private void createMainContent() {
        pdfPanel.setBackground(Color.DARK_GRAY);
        
        scrollPane = new JScrollPane(pdfPanel);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(16);
        
        add(scrollPane, BorderLayout.CENTER);
    }

    private void createStatusBar() {
        JPanel statusPanel = new JPanel(new BorderLayout());
        statusPanel.setBorder(BorderFactory.createEtchedBorder());
        
        statusLabel = new JLabel(" Ready");
        progressBar = new JProgressBar();
        progressBar.setVisible(false);
        progressBar.setPreferredSize(new Dimension(200, 18));
        
        statusPanel.add(statusLabel, BorderLayout.CENTER);
        statusPanel.add(progressBar, BorderLayout.EAST);
        
        add(statusPanel, BorderLayout.SOUTH);
    }

    private void setupKeyBindings() {
        InputMap inputMap = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actionMap = getRootPane().getActionMap();
        
        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "prevPage");
        actionMap.put("prevPage", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                previousPage();
            }
        });

        inputMap.put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "nextPage");
        actionMap.put("nextPage", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                nextPage();
            }
        });
    }

    // ========== Logic Methods ==========

    private void openFile() {
        JFileChooser fc = new JFileChooser(lastDirectory);
        fc.setFileFilter(new FileNameExtensionFilter("PDF Files (*.pdf)", "pdf"));
        
        if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = fc.getSelectedFile();
            lastDirectory = file.getParentFile();
            loadDocument(file);
        }
    }

    private void loadDocument(File file) {
        setStatus("Loading PDF...");
        showProgress(true);
        
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws Exception {
                pdfService.loadDocument(file);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    currentPage = 0;
                    zoomLevel = AppConfig.DEFAULT_ZOOM;
                    renderCurrentPage();
                    setTitle("PDF Viewer - " + file.getName());
                    setStatus("Loaded: " + file.getName() + " (" + pdfService.getPageCount() + " pages)");
                    updateUIState();
                } catch (Exception e) {
                    log.error("Failed to load PDF", e);
                    JOptionPane.showMessageDialog(MainWindow.this,
                        "Failed to load PDF: " + e.getMessage(),
                        "Load Error", JOptionPane.ERROR_MESSAGE);
                    setStatus("Failed to load PDF");
                } finally {
                    showProgress(false);
                }
            }
        };
        worker.execute();
    }

    private void renderCurrentPage() {
        if (pdfService.getPageCount() == 0) return;

        if (renderWorker != null && !renderWorker.isDone()) {
            renderWorker.cancel(true);
        }

        renderWorker = new SwingWorker<>() {
            @Override
            protected BufferedImage doInBackground() throws Exception {
                if (isTwoPageView) {
                    return pdfService.renderTwoPages(currentPage, zoomLevel);
                } else {
                    return pdfService.renderPage(currentPage, zoomLevel);
                }
            }

            @Override
            protected void done() {
                if (isCancelled()) return;
                try {
                    BufferedImage image = get();
                    pdfPanel.setImage(image);
                    updatePageInfo();
                    updateUIState();
                } catch (Exception e) {
                    if (!isCancelled()) {
                        log.error("Render error", e);
                    }
                }
            }
        };
        renderWorker.execute();
    }

    private void performOcr() {
        if (!ocrEnabled || !ocrService.isOperational()) {
             JOptionPane.showMessageDialog(this, "OCR Service is unavailable.", "Error", JOptionPane.ERROR_MESSAGE);
             return;
        }

        BufferedImage currentImage = pdfPanel.getCurrentImage();
        if (currentImage == null) {
            JOptionPane.showMessageDialog(this, "No page loaded", "OCR", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        Rectangle rect = pdfPanel.getSelectionRect();
        BufferedImage targetImage = currentImage;

        if (rect != null) {
            int x = Math.max(0, rect.x);
            int y = Math.max(0, rect.y);
            int w = Math.min(rect.width, targetImage.getWidth() - x);
            int h = Math.min(rect.height, targetImage.getHeight() - y);
            targetImage = targetImage.getSubimage(x, y, w, h);
        }
        
        setStatus("Running OCR...");
        showProgress(true);
        
        final BufferedImage finalImage = targetImage;

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() throws Exception {
                return ocrService.performOCR(finalImage);
            }

            @Override
            protected void done() {
                try {
                    String text = get();
                    showTextDialog("OCR Result", text);
                    setStatus("OCR Complete");
                } catch (Exception e) {
                    log.error("OCR failed", e);
                    JOptionPane.showMessageDialog(MainWindow.this,
                        "OCR failed: " + e.getMessage(),
                        "OCR Error", JOptionPane.ERROR_MESSAGE);
                    setStatus("OCR Failed");
                } finally {
                    showProgress(false);
                }
            }
        };
        worker.execute();
    }

    private void extractSelectedText() {
        Rectangle rect = pdfPanel.getSelectionRect();
        if (rect == null) {
            JOptionPane.showMessageDialog(this,
                "Please select a region first by clicking and dragging on the PDF",
                "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        try {
            String text = pdfService.getTextInRegion(currentPage, rect, zoomLevel);
            if (text.trim().isEmpty()) {
                JOptionPane.showMessageDialog(this,
                    "No text found in selected region.\nTry using OCR instead.",
                    "No Text", JOptionPane.INFORMATION_MESSAGE);
            } else {
                showTextDialog("Extracted Text", text);
            }
        } catch (Exception e) {
            log.error("Failed to extract text", e);
            JOptionPane.showMessageDialog(this,
                "Failed to extract text: " + e.getMessage(),
                "Extraction Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void splitPdf() {
        if (pdfService.getPageCount() == 0) {
            JOptionPane.showMessageDialog(this, "No PDF loaded", "Split PDF", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JPanel panel = new JPanel(new GridLayout(3, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        
        JTextField startField = new JTextField("1");
        JTextField endField = new JTextField(String.valueOf(pdfService.getPageCount()));
        
        panel.add(new JLabel("Start Page:"));
        panel.add(startField);
        panel.add(new JLabel("End Page:"));
        panel.add(endField);
        panel.add(new JLabel("Total Pages:"));
        panel.add(new JLabel(String.valueOf(pdfService.getPageCount())));

        int result = JOptionPane.showConfirmDialog(this, panel, 
            "Split PDF - Select Page Range", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            
        if (result == JOptionPane.OK_OPTION) {
            try {
                int start = Integer.parseInt(startField.getText().trim()) - 1;
                int end = Integer.parseInt(endField.getText().trim()) - 1;

                if (start < 0 || end >= pdfService.getPageCount() || start > end) {
                    JOptionPane.showMessageDialog(this, "Invalid page range.", "Invalid Range", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                JFileChooser fc = new JFileChooser(lastDirectory);
                fc.setDialogTitle("Save Split PDF");
                fc.setSelectedFile(new File("split_" + pdfService.getCurrentFile().getName()));
                fc.setFileFilter(new FileNameExtensionFilter("PDF Files", "pdf"));
                
                if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
                    File outputFile = fc.getSelectedFile();
                    if (!outputFile.getName().endsWith(".pdf")) {
                        outputFile = new File(outputFile.getAbsolutePath() + ".pdf");
                    }
                    
                    pdfService.splitPdf(outputFile, start, end);
                    JOptionPane.showMessageDialog(this,
                        String.format("Successfully saved pages %d-%d", start + 1, end + 1),
                        "Split Complete", JOptionPane.INFORMATION_MESSAGE);
                }
            } catch (Exception e) {
                log.error("Failed to split PDF", e);
                JOptionPane.showMessageDialog(this, "Failed to split PDF: " + e.getMessage(), "Split Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void showSearchDialog() {
        if (pdfService.getPageCount() == 0) return;
        
        String query = JOptionPane.showInputDialog(this, "Enter search text:", "Search PDF", JOptionPane.QUESTION_MESSAGE);
        if (query == null || query.trim().isEmpty()) return;
        
        setStatus("Searching...");
        showProgress(true);
        
        SwingWorker<List<Integer>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Integer> doInBackground() throws Exception {
                return pdfService.searchText(query);
            }

            @Override
            protected void done() {
                try {
                    List<Integer> pages = get();
                    if (pages.isEmpty()) {
                        JOptionPane.showMessageDialog(MainWindow.this, "Text not found.", "Result", JOptionPane.INFORMATION_MESSAGE);
                        setStatus("No results found");
                    } else {
                        String message = String.format("Found on %d page(s). Go to first result?", pages.size());
                        int result = JOptionPane.showConfirmDialog(MainWindow.this, message, "Search Results", JOptionPane.YES_NO_OPTION);
                        if (result == JOptionPane.YES_OPTION) {
                            goToPage(pages.get(0));
                        }
                        setStatus(String.format("Found '%s' on %d page(s)", query, pages.size()));
                    }
                } catch (Exception e) {
                    log.error("Search failed", e);
                    setStatus("Search failed");
                } finally {
                    showProgress(false);
                }
            }
        };
        worker.execute();
    }

    // Navigation & Helpers
    private void previousPage() {
        int step = isTwoPageView ? 2 : 1;
        if (currentPage - step >= 0) {
            currentPage -= step;
            renderCurrentPage();
        } else if (currentPage > 0) {
            currentPage = 0; 
            renderCurrentPage();
        }
    }

    private void nextPage() {
        int step = isTwoPageView ? 2 : 1;
        if (currentPage + step < pdfService.getPageCount()) {
            currentPage += step;
            renderCurrentPage();
        }
    }

    private void goToPage() {
        try {
            int page = Integer.parseInt(pageField.getText().trim()) - 1;
            goToPage(page);
        } catch (NumberFormatException e) {
            updatePageInfo();
        }
    }

    private void goToPage(int pageIndex) {
        if (pageIndex >= 0 && pageIndex < pdfService.getPageCount()) {
            currentPage = pageIndex;
            renderCurrentPage();
        } else {
            JOptionPane.showMessageDialog(this, "Invalid page number", "Warning", JOptionPane.WARNING_MESSAGE);
            updatePageInfo();
        }
    }

    private void zoomIn() {
        setZoom(Math.min(AppConfig.MAX_ZOOM, zoomLevel + AppConfig.ZOOM_STEP));
    }

    private void zoomOut() {
        setZoom(Math.max(AppConfig.MIN_ZOOM, zoomLevel - AppConfig.ZOOM_STEP));
    }

    private void setZoom(float zoom) {
        zoomLevel = zoom;
        renderCurrentPage();
    }

    private void fitToWidth() {
        BufferedImage currentImage = pdfPanel.getCurrentImage();
        if (currentImage == null) return;
        
        int viewportWidth = scrollPane.getViewport().getWidth() - 20;
        int imageWidth = currentImage.getWidth();
        float newZoom = (float) viewportWidth / imageWidth * zoomLevel;
        setZoom(Math.max(AppConfig.MIN_ZOOM, Math.min(AppConfig.MAX_ZOOM, newZoom)));
    }
    
    private void closeDocument() {
        pdfService.close();
        pdfPanel.setImage(null);
        currentPage = 0;
        setTitle("Yoshi PDF");
        setStatus("Ready");
        updateUIState();
    }
    
    private void exitApplication() {
        cleanup();
        System.exit(0);
    }

    private void updatePageInfo() {
        int total = pdfService.getPageCount();
        if (isTwoPageView) {
            int endPage = Math.min(currentPage + 2, total);
            pageField.setText((currentPage + 1) + "-" + endPage);
        } else {
            pageField.setText(String.valueOf(currentPage + 1));
        }
        pageLabel.setText("/ " + total);
    }

    private void updateUIState() {
        boolean hasDocument = pdfService.getPageCount() > 0;
        
        prevButton.setEnabled(hasDocument && currentPage > 0);
        
        int step = isTwoPageView ? 2 : 1;
        nextButton.setEnabled(hasDocument && currentPage + step <= pdfService.getPageCount()); // Cho phép next đến trang cuối cùng
        
        pageField.setEnabled(hasDocument);
        zoomInButton.setEnabled(hasDocument);
        zoomOutButton.setEnabled(hasDocument);
    }

    private void setStatus(String message) {
        statusLabel.setText(" " + message);
    }

    private void showProgress(boolean show) {
        progressBar.setVisible(show);
        if (show) progressBar.setIndeterminate(true);
    }

    private void showTextDialog(String title, String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(new Font("Monospaced", Font.PLAIN, 12));
        
        JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(600, 400));
        
        JOptionPane.showMessageDialog(this, scroll, title, JOptionPane.PLAIN_MESSAGE);
    }

    private void cleanup() {
        log.info("Cleaning up resources");
        pdfService.close();
        AppConfig.saveConfig();
    }
}