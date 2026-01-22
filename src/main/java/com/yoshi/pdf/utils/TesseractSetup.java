package com.yoshi.pdf.utils;

import com.yoshi.pdf.config.AppConfig;
import org.apache.commons.io.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.net.URL;

public class TesseractSetup {
    private static final Logger log = LoggerFactory.getLogger(TesseractSetup.class);
    private static final String KEY_TESS_PATH = "tesseract.path";
    private static final String WIN_DEFAULT_DIR = "C:\\Program Files\\Tesseract-OCR";
    private static final String WIN_INSTALLER_URL = "https://digi.bib.uni-mannheim.de/tesseract/tesseract-ocr-w64-setup-5.3.3.20231005.exe";
    private static final String VIE_DATA_URL = "https://github.com/tesseract-ocr/tessdata_fast/raw/main/vie.traineddata";

    public static String getDataPath() {
        String savedPath = AppConfig.get(KEY_TESS_PATH, null);
        if (isValidTessDir(savedPath)) {
            return savedPath + "\\tessdata";
        }

        String envPath = System.getenv("TESSDATA_PREFIX");
        if (envPath != null && new File(envPath).exists()) {
            return envPath;
        }
        
        if (isWindows() && isValidTessDir(WIN_DEFAULT_DIR)) {
            savePathToConfig(WIN_DEFAULT_DIR);
            return WIN_DEFAULT_DIR + "\\tessdata";
        }
        
        if (!isWindows()) {
            return "/usr/share/tesseract-ocr/4.00/tessdata"; 
        }

        return null;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }

    private static boolean isValidTessDir(String path) {
        if (path == null || path.isBlank()) return false;
        File dir = new File(path);
        if (!dir.exists() || !dir.isDirectory()) return false;
        
        if (isWindows()) {
            return new File(dir, "tesseract.exe").exists();
        }
        return true;
    }

    private static void savePathToConfig(String path) {
        AppConfig.set(KEY_TESS_PATH, path);
        AppConfig.saveConfig();
        log.info("Saved Tesseract path to config: {}", path);
    }

    public static boolean checkAndSetup() {
        if (getDataPath() != null) {
            return true;
        }

        if (!isWindows()) {
            log.info("Non-Windows OS detected. Skipping auto-installer.");
            return true; 
        }

        Object[] options = {"Chọn thư mục đã cài", "Tải và Cài đặt mới", "Bỏ qua"};
        int choice = JOptionPane.showOptionDialog(null,
            "Không tìm thấy Tesseract OCR (cần thiết để nhận dạng văn bản).\n" +
            "Bạn đã cài đặt phần mềm này chưa?",
            "Cấu hình Tesseract",
            JOptionPane.YES_NO_CANCEL_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options,
            options[0]);

        if (choice == 0) {
            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            fc.setDialogTitle("Chọn thư mục cài đặt Tesseract (nơi chứa file tesseract.exe)");
            
            if (fc.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                File selectedDir = fc.getSelectedFile();
                if (isValidTessDir(selectedDir.getAbsolutePath())) {
                    savePathToConfig(selectedDir.getAbsolutePath());
                    JOptionPane.showMessageDialog(null, "Cấu hình thành công!");
                    
                    checkLanguagePack(selectedDir);
                    return true;
                } else {
                    JOptionPane.showMessageDialog(null, 
                        "Thư mục không hợp lệ!\nKhông tìm thấy file 'tesseract.exe' trong thư mục này.", 
                        "Lỗi", JOptionPane.ERROR_MESSAGE);
                    return false;
                }
            }
        } else if (choice == 1) {
            boolean installed = installTesseractWindows();
            if (installed) {
                if (isValidTessDir(WIN_DEFAULT_DIR)) {
                    savePathToConfig(WIN_DEFAULT_DIR);
                    checkLanguagePack(new File(WIN_DEFAULT_DIR));
                    return true;
                }
            }
            return installed;
        }

        return false;
    }

    private static void checkLanguagePack(File installDir) {
        File tessDataDir = new File(installDir, "tessdata");
        File vieData = new File(tessDataDir, "vie.traineddata");
        if (!vieData.exists()) {
            downloadVietnameseLanguage(vieData);
        }
    }

    private static boolean installTesseractWindows() {
        try {
            File installer = new File(System.getProperty("java.io.tmpdir"), "tesseract_setup.exe");
            
            log.info("Downloading installer...");
            JOptionPane.showMessageDialog(null, "Đang tải bộ cài đặt Tesseract...\nVui lòng chờ 1-2 phút.");
            
            FileUtils.copyURLToFile(new URL(WIN_INSTALLER_URL), installer);
            
            JOptionPane.showMessageDialog(null, 
                "Bộ cài đặt đã tải xong.\n" +
                "Hệ thống sẽ mở bộ cài, vui lòng nhấn Next > Next > Finish liên tục.",
                "Hướng dẫn", JOptionPane.INFORMATION_MESSAGE);
                
            Process p = Runtime.getRuntime().exec(installer.getAbsolutePath());
            int exitCode = p.waitFor();
            
            installer.delete();
            return (exitCode == 0);
        } catch (Exception e) {
            log.error("Installation failed", e);
            JOptionPane.showMessageDialog(null, "Lỗi cài đặt: " + e.getMessage());
            return false;
        }
    }

    private static void downloadVietnameseLanguage(File dest) {
        int choice = JOptionPane.showConfirmDialog(null, 
            "Đã cài Tesseract nhưng thiếu gói Tiếng Việt.\nBạn có muốn tải ngay không?", 
            "Language Pack", JOptionPane.YES_NO_OPTION);
            
        if (choice != JOptionPane.YES_OPTION) return;

        try {
            if (!dest.getParentFile().exists()) {
                dest.getParentFile().mkdirs();
            }
            
            FileUtils.copyURLToFile(new URL(VIE_DATA_URL), dest);
            JOptionPane.showMessageDialog(null, "Đã cài đặt gói Tiếng Việt thành công!");
        } catch (IOException e) {
            log.error("Failed to download lang pack", e);
            JOptionPane.showMessageDialog(null, 
                "Không thể tải gói ngôn ngữ tự động (có thể do quyền Admin).\n" +
                "Vui lòng chạy ứng dụng với quyền Administrator hoặc tải thủ công.",
                "Lỗi Quyền Truy Cập", JOptionPane.WARNING_MESSAGE);
        }
    }
}