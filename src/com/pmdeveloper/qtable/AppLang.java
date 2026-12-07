package com.pmdeveloper.qtable;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** In-app EN / TH language switcher. Thai source literals are mapped to English at render time. */
public final class AppLang {
    private static final String PREFS = "qtable_prefs";
    private static final String KEY = "app_lang";
    private static final Map<String, String> EN = new HashMap<>();
    private static volatile boolean thai = Locale.getDefault().getLanguage().equals("th");

    static {
        Map<String, String> m = EN;
        m.put(" (ปกติ ", " (regular ");
        m.put(" · โปรเปิดตัว)", " · launch promo)");
        m.put(" · ซูม 100%", " · 100% zoom");
        m.put(" · ภาพรวม", " · Overview");
        m.put(" · ออฟไลน์ 100%", " · 100% offline");
        m.put(" แถว", " rows");
        m.put(" ใน Downloads แล้ว", " to Downloads");
        m.put(" ครั้งแล้ว อัปเกรดเป็น Pro เพื่อสแกนไม่จำกัด", " per day. Upgrade to Pro for unlimited scans");
        m.put(" ช่อง · แตะเพื่อดูพรีวิวภาพรวม", " cells · tap to open overview");
        m.put(" ตลอดชีพ", " lifetime");
        m.put(" ตลอดชีพ)", " lifetime)");
        m.put("\nข้อมูลและภาพทั้งหมดประมวลผลในเครื่อง 100% ไม่อัปโหลดขึ้นคลาวด์", "\nAll data and images are processed 100% on-device. Nothing is uploaded to the cloud.");
        m.put("OpenThai 2.2 · PP-DocLayout-M · SLANet+ พร้อมใช้งาน 100% (Offline)", "OpenThai 2.2 · PP-DocLayout-M · SLANet+ ready 100% (Offline)");
        m.put("Pro ตลอดชีพ · ออฟไลน์ 100%", "Pro lifetime · 100% offline");
        m.put("เครื่องมือแก้ไขตาราง", "Table tools");
        m.put("เปลี่ยนชื่อตาราง", "Rename table");
        m.put("เพิ่มแถวใหม่ (+ แถว)", "Add row (+ row)");
        m.put("เพิ่มคอลัมน์ใหม่ (+ คอลัมน์)", "Add column (+ column)");
        m.put("เมนูเพิ่มเติม & ตั้งค่า", "More & Settings");
        m.put("เมนูเพิ่มเติม", "More");
        m.put("เลือกภาพ หรือ PDF ตาราง", "Choose table image or PDF");
        m.put("เลือกภาพหรือ PDF จากแท็บ \"สแกน\" เพื่อดูตารางภาพรวมทั้งหมดที่นี่", "Choose an image or PDF from the \"Scan\" tab to see the full table overview here");
        m.put("เหลือ ", "Now ");
        m.put("แก้ไขช่อง (", "Edit cell (");
        m.put("แกะตารางสำเร็จ: ", "Table extracted: ");
        m.put("แชร์", "Share");
        m.put("แชร์ไฟล์ Excel", "Share Excel file");
        m.put("แชร์ไม่สำเร็จ: ", "Share failed: ");
        m.put("แตะที่ช่องเพื่อแก้ไข · แตะไอคอนกรอบมุมขวาเพื่อซูม 100%", "Tap a cell to edit · tap the frame icon at top right to zoom 100%");
        m.put("แปลงตารางภาพ / PDF เป็น Excel", "Convert table image / PDF to Excel");
        m.put("โหมดทดลองใช้ไม่สามารถแชร์ไฟล์ได้ อัปเกรดเป็น Pro เพื่อปลดล็อกการแชร์ทุกฟังก์ชัน", "Trial mode cannot share files. Upgrade to Pro to unlock all sharing.");
        m.put("โหลดโมเดลไม่ครบ (text=%d, layout=%d, table=%d)", "Model files incomplete (text=%d, layout=%d, table=%d)");
        m.put("โหลดโมเดลไม่สำเร็จ: ", "Failed to load models: ");
        m.put("ไปหน้าสแกน", "Go to Scan");
        m.put("ไม่พบหน้าเอกสารสำหรับประมวลผล", "No document page found to process");
        m.put("ไม่สามารถเชื่อมต่อ Google Play Billing ได้ กรุณาตรวจสอบ Play Store", "Cannot connect to Google Play Billing. Please check the Play Store.");
        m.put("ไม่สามารถเชื่อมต่อ Google Play เพื่อตรวจสอบสิทธิ์ได้", "Cannot connect to Google Play to verify purchases");
        m.put("ไม่สามารถเตรียมโมเดล AI: ", "Cannot prepare AI models: ");
        m.put("ไม่สามารถเปิดไฟล์ที่เลือกได้", "Cannot open the selected file");
        m.put("ไม่สามารถเปิดกล้องถ่ายภาพได้", "Cannot open the camera");
        m.put("ไม่สามารถเปิดหน้าชำระเงิน Google Play ได้", "Cannot open Google Play checkout");
        m.put("ไม่สามารถดำเนินการ Google Play ได้ (รหัส ", "Google Play request failed (code ");
        m.put("ไม่สามารถอ่านไฟล์ภาพได้", "Cannot read the image file");
        m.put("ไว้ทีหลัง (ใช้งานโหมดทดลองใช้ต่อ)", "Maybe later (continue with trial)");
        m.put("กำลังเตรียมโมเดล AI ตารางออฟไลน์ (27.5 MB)...", "Preparing offline table AI models (27.5 MB)...");
        m.put("กำลังเตรียมภาพตาราง...", "Preparing table image...");
        m.put("กำลังแกะโครงสร้างตาราง...", "Extracting table structure...");
        m.put("กำลังนำเข้าไฟล์...", "Importing file...");
        m.put("กำลังวิเคราะห์โครงสร้างตาราง...", "Analyzing table structure...");
        m.put("กู้คืนสิทธิ์ Pro เรียบร้อยแล้ว ✓", "Pro restored successfully");
        m.put("กู้คืนสิทธิ์การซื้อ (Restore Purchase)", "Restore Purchase");
        m.put("คอลัมน์ ", "Column ");
        m.put("คัดลอกตาราง (TSV สำหรับ Sheets/Excel)", "Copy table (TSV for Sheets/Excel)");
        m.put("คัดลอกตารางพร้อมวางใน Excel/Sheets แล้ว", "Table copied, ready to paste into Excel/Sheets");
        m.put("ตกลง", "OK");
        m.put("ตั้งชื่อตาราง", "Name table");
        m.put("ตาราง_", "table_");
        m.put("ตารางใหม่", "New table");
        m.put("ตารางจากกล้อง", "Camera table");
        m.put("ตารางที่บันทึก", "Saved table");
        m.put("ถ่ายรูปตารางด้วยกล้อง", "Photograph a table");
        m.put("บันทึก ", "Saved ");
        m.put("บันทึก Excel", "Save Excel");
        m.put("บันทึก", "Save");
        m.put("บันทึกไฟล์ไม่สำเร็จ: ", "Save failed: ");
        m.put("ปกติ ", "Regular ");
        m.put("ประมวลผลตารางล้มเหลว", "Table processing failed");
        m.put("ประวัติ (", "History (");
        m.put("ประวัติตารางทั้งหมด (", "All saved tables (");
        m.put("ปลดล็อก Pro ถาวร ", "Unlock Pro forever ");
        m.put("ปลดล็อก Pro ถาวรสำเร็จ ✓", "Pro unlocked forever");
        m.put("ปลดล็อก QTable Pro (", "Unlock QTable Pro (");
        m.put("ปลดล็อก QTable Pro ถาวร ออฟไลน์ 100%", "Unlock QTable Pro forever, 100% offline");
        m.put("ปลดล็อกสแกนไม่จำกัด + PDF 10 หน้า + แชร์ Excel ทันที", "Unlock unlimited scans + 10-page PDF + instant Excel sharing");
        m.put("ปิด", "Close");
        m.put("ผลรวม ", "Sum of ");
        m.put("พบสิทธิ์ Pro เดิมและกู้คืนให้แล้ว ✓", "Existing Pro found and restored");
        m.put("พรีวิว", "Preview");
        m.put("ฟรีวันนี้ ", "Free today ");
        m.put("ยกเลิก", "Cancel");
        m.put("ยกเลิกการชำระเงิน", "Payment cancelled");
        m.put("ยกเลิกการสแกนแล้ว", "Scan cancelled");
        m.put("ยังไม่พบประวัติการซื้อ Pro ในบัญชี Google นี้", "No Pro purchase found for this Google account");
        m.put("ยังไม่พบรายการสินค้าบน Google Play Store กรุณาตรวจสอบอินเทอร์เน็ตแล้วลองใหม่", "Product not found on Google Play. Check your internet and try again.");
        m.put("ยังไม่มีตารางที่บันทึก ลองสแกนจากแท็บ \"สแกน\"", "No saved tables yet. Try scanning from the \"Scan\" tab.");
        m.put("ยังไม่มีตารางพรีวิว", "No table to preview yet");
        m.put("ลบแถวนี้", "Delete row");
        m.put("ลบแถวว่าง ", "Removed empty rows: ");
        m.put("ลบแถวว่างทั้งหมด", "Remove all empty rows");
        m.put("ลบประวัติตาราง", "Delete saved table");
        m.put("ล่าสุด: ", "Latest: ");
        m.put("สแกน", "Scan");
        m.put("สแกนไม่สำเร็จ: ", "Scan failed: ");
        m.put("สแกนตารางไม่จำกัดต่อวัน · แปลง PDF สูงสุด 10 หน้าพร้อมกัน · แชร์ไฟล์ Excel (.xlsx) และ CSV เข้า LINE / Google Sheets · เก็บประวัติตารางไม่จำกัด", "Unlimited scans per day · convert up to 10 PDF pages at once · share Excel (.xlsx) and CSV to LINE / Google Sheets · unlimited table history");
        m.put("สแกนตารางราคา บิล ใบสต็อก หรือ PDF ออฟไลน์ 100%", "Scan price lists, bills, stock sheets or PDFs, 100% offline");
        m.put("สถานะเครื่องยนต์ออฟไลน์", "Offline engine status");
        m.put("สลับเป็นธีม Carbon Dark", "Switch to Carbon Dark theme");
        m.put("สลับเป็นธีม Ceramic Light", "Switch to Ceramic Light theme");
        m.put("สลับมุมมองภาพรวมหรือซูม 100%", "Toggle overview or 100% zoom");
        m.put("สิทธิ์สแกนฟรีวันนี้ครบ ", "Free scan limit reached: ");
        m.put("สิทธิ์สแกนฟรีวันนี้ครบแล้ว อัปเกรดเป็น Pro เพื่อสแกนไม่จำกัด", "Free scan limit reached today. Upgrade to Pro for unlimited scans.");
        m.put("ดูโฆษณาสั้น รับเพิ่ม +2 ครั้งฟรี", "Watch Ad for +2 Free Credits");
        m.put("รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!", "Earned +2 free credits!");
        m.put("กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่", "Ad loading... please try again in a moment");
    }

    private AppLang() {}

    /** Load the persisted language (auto-detect from device locale when unset). */
    public static void init(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String v = sp.getString(KEY, null);
        if (v == null) v = Locale.getDefault().getLanguage().equals("th") ? "th" : "en";
        thai = "th".equals(v);
    }

    public static boolean isThai(Context ctx) { return thai; }

    public static void set(Context ctx, boolean useThai) {
        thai = useThai;
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, useThai ? "th" : "en").apply();
    }

    public static String str(Context ctx, String en, String th) { return thai ? th : en; }

    /** Translate a Thai source string to the active language (unknown strings pass through). */
    public static String t(String th) {
        if (thai) return th;
        String e = EN.get(th);
        return e != null ? e : th;
    }
}
