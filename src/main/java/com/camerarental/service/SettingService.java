package com.camerarental.service;

import com.camerarental.entity.*;
import com.camerarental.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class SettingService {

    public static final String KEY_LATE_FEE_PERCENT = "late_fee_percent";
    public static final String KEY_DEFAULT_DEPOSIT_PERCENT = "default_deposit_percent";
    public static final String KEY_DEFAULT_DEPOSIT_AMOUNT = "default_deposit_amount";
    public static final String KEY_MAX_RENTAL_DAYS = "max_rental_days";
    public static final String KEY_DUE_WARNING_DAYS = "due_warning_days";
    public static final String KEY_SHOP_NAME = "shop_name";
    public static final String KEY_SHOP_ADDRESS = "shop_address";
    public static final String KEY_SHOP_PHONE = "shop_phone";
    public static final String KEY_PAGE_SIZE = "page_size";

    private final SystemSettingRepository settingRepository;
    private final UserRepository userRepository;
    private final ActivityLogRepository activityLogRepository;
    private final CategoryRepository categoryRepository;
    private final EquipmentRepository equipmentRepository;
    private final CustomerRepository customerRepository;
    private final RentalOrderRepository rentalOrderRepository;

    public SettingService(SystemSettingRepository settingRepository,
                          UserRepository userRepository,
                          ActivityLogRepository activityLogRepository,
                          CategoryRepository categoryRepository,
                          EquipmentRepository equipmentRepository,
                          CustomerRepository customerRepository,
                          RentalOrderRepository rentalOrderRepository) {
        this.settingRepository = settingRepository;
        this.userRepository = userRepository;
        this.activityLogRepository = activityLogRepository;
        this.categoryRepository = categoryRepository;
        this.equipmentRepository = equipmentRepository;
        this.customerRepository = customerRepository;
        this.rentalOrderRepository = rentalOrderRepository;
    }

    @Transactional
    public void ensureDefaultSettings() {
        saveDefaultIfAbsent(KEY_LATE_FEE_PERCENT, "150", "Hệ số phạt trả trễ mỗi ngày (% giá thuê/ngày)");
        saveDefaultIfAbsent(KEY_DEFAULT_DEPOSIT_PERCENT, "1000", "Tỷ lệ tiền cọc mặc định (% so với đơn giá thuê/ngày)");
        saveDefaultIfAbsent(KEY_DEFAULT_DEPOSIT_AMOUNT, "3000000", "Mức tiền cọc cố định mặc định (VNĐ)");
        saveDefaultIfAbsent(KEY_MAX_RENTAL_DAYS, "14", "Số ngày thuê tối đa cho mỗi phiếu");
        saveDefaultIfAbsent(KEY_DUE_WARNING_DAYS, "1", "Số ngày cảnh báo sắp đến hạn trả");
        saveDefaultIfAbsent(KEY_SHOP_NAME, "ProCam Rental Studio", "Tên cửa hàng hiển thị trên hệ thống và phiếu in");
        saveDefaultIfAbsent(KEY_SHOP_ADDRESS, "128 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh", "Địa chỉ cửa hàng trên biên nhận in");
        saveDefaultIfAbsent(KEY_SHOP_PHONE, "0909 888 999", "Số điện thoại hotline cửa hàng");
        saveDefaultIfAbsent(KEY_PAGE_SIZE, "10", "Số dòng mặc định hiển thị trên mỗi trang danh sách");
    }

    private void saveDefaultIfAbsent(String key, String defaultValue, String description) {
        if (!settingRepository.existsById(key)) {
            settingRepository.save(new SystemSetting(key, defaultValue, description));
        }
    }

    public Map<String, String> getAllSettingsMap() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put(KEY_LATE_FEE_PERCENT, "150");
        map.put(KEY_DEFAULT_DEPOSIT_PERCENT, "1000");
        map.put(KEY_DEFAULT_DEPOSIT_AMOUNT, "3000000");
        map.put(KEY_MAX_RENTAL_DAYS, "14");
        map.put(KEY_DUE_WARNING_DAYS, "1");
        map.put(KEY_SHOP_NAME, "ProCam Rental Studio");
        map.put(KEY_SHOP_ADDRESS, "128 Nguyễn Huệ, Quận 1, TP. Hồ Chí Minh");
        map.put(KEY_SHOP_PHONE, "0909 888 999");
        map.put(KEY_PAGE_SIZE, "10");

        for (SystemSetting s : settingRepository.findAll()) {
            map.put(s.getSettingKey(), s.getSettingValue());
        }
        return map;
    }

    public String getString(String key, String defaultValue) {
        return settingRepository.findById(key)
                .map(SystemSetting::getSettingValue)
                .orElse(defaultValue);
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(getString(key, String.valueOf(defaultValue)).trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    @Transactional
    public void updateSystemSettings(Map<String, String> updates, User actor) {
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue() != null ? entry.getValue().trim() : "";
            SystemSetting setting = settingRepository.findById(key)
                    .orElse(new SystemSetting(key, val, ""));
            setting.setSettingValue(val);
            settingRepository.save(setting);
        }
        logActivity(actor, "CẬP NHẬT CÀI ĐẶT HỆ THỐNG",
                "Đã lưu cấu hình tham số nghiệp vụ & thông tin cửa hàng (" + updates.getOrDefault(KEY_SHOP_NAME, "") + ")");
    }

    @Transactional
    public User updateOwnProfile(Long userId, String fullName, String phone, String email) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản!"));
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Họ và tên không được để trống!");
        }
        user.setFullName(fullName.trim());
        user.setPhone(phone != null ? phone.trim() : null);
        user.setEmail(email != null ? email.trim() : null);
        User saved = userRepository.save(user);
        logActivity(saved, "CẬP NHẬT HỒ SƠ CÁ NHÂN", "Cập nhật thông tin cá nhân: " + saved.getFullName());
        return saved;
    }

    @Transactional
    public void changeOwnPassword(Long userId, String oldPassword, String newPassword, String confirmPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy tài khoản!"));
        if (oldPassword == null || !user.getPassword().equals(oldPassword)) {
            throw new IllegalArgumentException("Mật khẩu cũ không chính xác!");
        }
        if (newPassword == null || newPassword.trim().length() < 4) {
            throw new IllegalArgumentException("Mật khẩu mới phải có ít nhất 4 ký tự!");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new IllegalArgumentException("Xác nhận mật khẩu mới không khớp!");
        }
        user.setPassword(newPassword);
        userRepository.save(user);
        logActivity(user, "ĐỔI MẬT KHẨU", "Đã thay đổi mật khẩu tài khoản cá nhân");
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public User createUser(String username, String password, String fullName,
                           String phone, String email, User.Role role, User adminActor) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Tên đăng nhập không được để trống!");
        }
        String cleanUsername = username.trim().toLowerCase();
        if (userRepository.findByUsername(cleanUsername).isPresent()) {
            throw new IllegalArgumentException("Tên đăng nhập '" + cleanUsername + "' đã tồn tại!");
        }
        if (password == null || password.trim().length() < 4) {
            throw new IllegalArgumentException("Mật khẩu phải có ít nhất 4 ký tự!");
        }
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new IllegalArgumentException("Họ tên nhân viên không được để trống!");
        }
        User newUser = new User(
                cleanUsername,
                password.trim(),
                fullName.trim(),
                phone != null ? phone.trim() : null,
                email != null ? email.trim() : null,
                role != null ? role : User.Role.STAFF
        );
        User saved = userRepository.save(newUser);
        logActivity(adminActor, "THÊM TÀI KHOẢN MỚI",
                "Tạo tài khoản @" + saved.getUsername() + " (" + saved.getFullName() + " - " + saved.getRole().name() + ")");
        return saved;
    }

    @Transactional
    public void changeUserRole(Long targetUserId, User.Role newRole, User adminActor) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng!"));
        if (target.getId().equals(adminActor.getId()) && newRole != User.Role.ADMIN) {
            throw new IllegalArgumentException("Bạn không thể tự hạ quyền Quản trị viên của chính mình!");
        }
        target.setRole(newRole);
        userRepository.save(target);
        logActivity(adminActor, "PHÂN QUYỀN TÀI KHOẢN",
                "Đổi vai trò tài khoản @" + target.getUsername() + " thành " + newRole.getDisplayName());
    }

    @Transactional
    public void toggleUserActive(Long targetUserId, User adminActor) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng!"));
        if (target.getId().equals(adminActor.getId())) {
            throw new IllegalArgumentException("Bạn không thể tự khóa tài khoản đang đăng nhập của chính mình!");
        }
        target.setActive(!target.isActive());
        userRepository.save(target);
        logActivity(adminActor, target.isActive() ? "MỞ KHÓA TÀI KHOẢN" : "KHÓA TÀI KHOẢN",
                (target.isActive() ? "Mở khóa" : "Khóa") + " tài khoản @" + target.getUsername() + " (" + target.getFullName() + ")");
    }

    @Transactional
    public void resetUserPassword(Long targetUserId, String newPassword, User adminActor) {
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy người dùng!"));
        if (newPassword == null || newPassword.trim().length() < 4) {
            throw new IllegalArgumentException("Mật khẩu đặt lại phải có ít nhất 4 ký tự!");
        }
        target.setPassword(newPassword.trim());
        userRepository.save(target);
        logActivity(adminActor, "ĐẶT LẠI MẬT KHẨU",
                "Đã đặt lại mật khẩu mới cho tài khoản @" + target.getUsername() + " (" + target.getFullName() + ")");
    }

    @Transactional
    public void logActivity(User actor, String actionType, String details) {
        String username = (actor != null) ? actor.getUsername() : "system";
        String fullName = (actor != null) ? actor.getFullName() : "Hệ thống";
        activityLogRepository.save(new ActivityLog(username, fullName, actionType, details));
    }

    public List<ActivityLog> getRecentLogs() {
        return activityLogRepository.findTop50ByOrderByCreatedAtDesc();
    }

    public String generateSqlBackup(User actor) {
        logActivity(actor, "SAO LƯU DỮ LIỆU", "Xuất file sao lưu cơ sở dữ liệu (.sql)");
        StringBuilder sb = new StringBuilder();
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"));
        sb.append("-- ===================================================================\n");
        sb.append("-- BẢN SAO LƯU DỮ LIỆU HỆ THỐNG PROCAM STUDIO\n");
        sb.append("-- Thời gian sao lưu: ").append(now).append("\n");
        sb.append("-- Người thực hiện: ").append(actor != null ? actor.getFullName() : "Admin").append("\n");
        sb.append("-- ===================================================================\n\n");

        sb.append("-- 1. BẢNG CÀI ĐẶT HỆ THỐNG (settings)\n");
        for (SystemSetting s : settingRepository.findAll()) {
            sb.append(String.format(
                    "REPLACE INTO settings (setting_key, setting_value, description) VALUES ('%s', '%s', '%s');\n",
                    escapeSql(s.getSettingKey()), escapeSql(s.getSettingValue()), escapeSql(s.getDescription())));
        }

        sb.append("\n-- 2. BẢNG NGƯỜI DÙNG (users)\n");
        for (User u : userRepository.findAll()) {
            sb.append(String.format(
                    "REPLACE INTO users (id, username, password, full_name, phone, email, role, active) VALUES (%d, '%s', '%s', '%s', '%s', '%s', '%s', %d);\n",
                    u.getId(), escapeSql(u.getUsername()), escapeSql(u.getPassword()),
                    escapeSql(u.getFullName()), escapeSql(u.getPhone()), escapeSql(u.getEmail()),
                    u.getRole().name(), u.isActive() ? 1 : 0));
        }

        sb.append("\n-- 3. BẢNG DANH MỤC (categories)\n");
        for (Category c : categoryRepository.findAll()) {
            sb.append(String.format(
                    "REPLACE INTO categories (id, name, description) VALUES (%d, '%s', '%s');\n",
                    c.getId(), escapeSql(c.getName()), escapeSql(c.getDescription())));
        }

        sb.append("\n-- 4. BẢNG THIẾT BỊ (equipments)\n");
        for (Equipment e : equipmentRepository.findAll()) {
            sb.append(String.format(
                    "REPLACE INTO equipments (id, code, name, brand, category_id, daily_rate, deposit_amount, status, condition_note) VALUES (%d, '%s', '%s', '%s', %d, %s, %s, '%s', '%s');\n",
                    e.getId(), escapeSql(e.getCode()), escapeSql(e.getName()), escapeSql(e.getBrand()),
                    e.getCategory() != null ? e.getCategory().getId() : 1L,
                    e.getDailyRate().toPlainString(), e.getDepositAmount().toPlainString(),
                    e.getStatus().name(), escapeSql(e.getConditionNote())));
        }

        sb.append("\n-- 5. BẢNG KHÁCH HÀNG (customers)\n");
        for (Customer c : customerRepository.findAll()) {
            sb.append(String.format(
                    "REPLACE INTO customers (id, full_name, phone, cccd, email, address) VALUES (%d, '%s', '%s', '%s', '%s', '%s');\n",
                    c.getId(), escapeSql(c.getFullName()), escapeSql(c.getPhone()),
                    escapeSql(c.getCccd()), escapeSql(c.getEmail()), escapeSql(c.getAddress())));
        }

        sb.append("\n-- 6. THỐNG KÊ TỔNG QUAN PHIẾU THUÊ (rental_orders: ").append(rentalOrderRepository.count()).append(" phiếu)\n");
        for (RentalOrder o : rentalOrderRepository.findAll()) {
            sb.append(String.format(
                    "-- Phiếu %s | Khách: %s | Từ %s đến %s | Trạng thái: %s | Doanh thu: %s VNĐ\n",
                    o.getOrderCode(), o.getCustomer().getFullName(),
                    o.getStartDate(), o.getExpectedReturnDate(),
                    o.getStatus().name(), o.getFinalTotalAmount().toPlainString()));
        }

        return sb.toString();
    }

    private String escapeSql(String val) {
        if (val == null) return "";
        return val.replace("'", "''");
    }

    // ===================================================================
    // 5. TRỢ LÝ AI CHATBOT (KẾT NỐI TRỰC TIẾP CSDL MYSQL)
    // ===================================================================
    public Map<String, Object> askAiAssistant(String rawMessage, boolean isAdmin) {
        String msg = rawMessage != null ? rawMessage.trim() : "";
        String lower = msg.toLowerCase();

        List<Equipment> allEquipments = equipmentRepository.findAll();
        List<Equipment> availableEquipments = new ArrayList<>();
        for (Equipment e : allEquipments) {
            if (e.getStatus() == Equipment.Status.AVAILABLE) {
                availableEquipments.add(e);
            }
        }
        List<RentalOrder> overdueOrders = rentalOrderRepository.findOverdueOrders( java.time.LocalDate.now());

        String reply;
        if (containsAny(lower, "rảnh", "sẵn sàng", "trống", "còn máy", "danh sách máy")) {
            StringBuilder sb = new StringBuilder();
            sb.append("Hiện có <strong>").append(availableEquipments.size()).append("/")
              .append(allEquipments.size()).append(" thiết bị đang Sẵn sàng</strong> trong kho:<br><div style='margin-top:6px;'>");
            for (Equipment e : availableEquipments) {
                sb.append("<div style='padding:5px 8px; margin-bottom:5px; border-radius:6px; background:rgba(37,99,235,0.08); border-left:3px solid #2563eb;'>")
                  .append("<strong>").append(e.getCode()).append(" - ").append(e.getName()).append("</strong><br>")
                  .append("<span style='color:#059669; font-weight:600;'>").append(formatVnd(e.getDailyRate())).append("/ngày</span>")
                  .append(" &bull; Cọc: ").append(formatVnd(e.getDepositAmount()))
                  .append("</div>");
            }
            sb.append("</div><a href='/rentals/create' style='font-weight:600; color:#2563eb;'>&rarr; Lập phiếu thuê ngay</a>");
            reply = sb.toString();
        } else if (containsAny(lower, "tư vấn", "combo", "chân dung", "cưới", "quay", "mv", "sự kiện", "du lịch", "vlog")) {
            if (containsAny(lower, "chân dung", "cưới", "chụp")) {
                reply = "📸 <strong>Gợi ý Combo Chụp Chân Dung / Cưới (Đang sẵn sàng):</strong><br>"
                        + "&bull; <strong>Body:</strong> Sony A7 Mark IV (450,000 đ/ngày) hoặc Fujifilm X-T5 (350,000 đ/ngày)<br>"
                        + "&bull; <strong>Lens xóa phông:</strong> Sigma 85mm f/1.4 Art (200,000 đ/ngày)<br>"
                        + "&bull; <strong>Tổng giá thuê:</strong> từ <strong>550,000 đ - 650,000 đ/ngày</strong>.<br>"
                        + "<a href='/rentals/create' style='font-weight:600; color:#2563eb;'>&rarr; Chọn combo này lập phiếu</a>";
            } else {
                reply = "🎬 <strong>Gợi ý Combo Quay MV / Sự Kiện (Đang sẵn sàng):</strong><br>"
                        + "&bull; <strong>Body:</strong> Sony Alpha A7 Mark IV (450,000 đ/ngày)<br>"
                        + "&bull; <strong>Lens đa dụng:</strong> Sony FE 24-70mm f/2.8 GM II (300,000 đ/ngày)<br>"
                        + "&bull; <strong>Chống rung &amp; Đèn:</strong> Gimbal DJI RS3 Pro (220,000 đ) + Đèn Amaran 200x S (180,000 đ)<br>"
                        + "&bull; <strong>Tổng trọn bộ:</strong> <strong>1,150,000 đ/ngày</strong>.<br>"
                        + "<a href='/rentals/create' style='font-weight:600; color:#2563eb;'>&rarr; Chọn combo này lập phiếu</a>";
            }
        } else if (containsAny(lower, "quá hạn", "trễ hạn", "chưa trả", "phạt")) {
            if (overdueOrders.isEmpty()) {
                reply = "✅ Hiện tại không có phiếu thuê nào bị quá hạn.";
            } else {
                int latePercent = getInt(KEY_LATE_FEE_PERCENT, 150);
                StringBuilder sb = new StringBuilder("⚠️ Có <strong>" + overdueOrders.size() + " phiếu đang quá hạn</strong>:<br>");
                for (RentalOrder o : overdueOrders) {
                    long days = o.getOverdueDays();
                    java.math.BigDecimal fee = o.getDailyRateSum()
                            .multiply(java.math.BigDecimal.valueOf(days))
                            .multiply(java.math.BigDecimal.valueOf(latePercent))
                            .divide(java.math.BigDecimal.valueOf(100));
                    sb.append("<div style='padding:6px 8px; margin-top:6px; border-radius:6px; background:rgba(239,68,68,0.1); border-left:3px solid #ef4444;'>")
                      .append("<strong>").append(o.getOrderCode()).append("</strong> - ").append(o.getCustomer().getFullName())
                      .append(" (").append(o.getCustomer().getPhone()).append(")<br>")
                      .append("Trễ <strong>").append(days).append(" ngày</strong> &bull; Phạt dự kiến: <strong style='color:#dc2626;'>").append(formatVnd(fee)).append("</strong><br>")
                      .append("<a href='/rentals/").append(o.getId()).append("' style='font-weight:600; color:#dc2626;'>&rarr; Xử lý nhận trả</a></div>");
                }
                reply = sb.toString();
            }
        } else if (containsAny(lower, "sony", "canon", "fuji", "dji", "sigma", "rode", "aputure", "lens", "flycam", "đèn", "mic")) {
            StringBuilder sb = new StringBuilder();
            int count = 0;
            for (Equipment e : allEquipments) {
                String info = (e.getCode() + " " + e.getName() + " " + e.getBrand() + " " + e.getCategory().getName()).toLowerCase();
                if (info.contains(lower)
                        || (lower.contains("sony") && info.contains("sony"))
                        || (lower.contains("canon") && info.contains("canon"))
                        || (lower.contains("dji") && info.contains("dji"))
                        || (lower.contains("lens") && info.contains("lens"))) {
                    count++;
                    String st = e.getStatus() == Equipment.Status.AVAILABLE ? "<span style='color:#059669;'>[Sẵn sàng]</span>"
                              : (e.getStatus() == Equipment.Status.RENTED ? "<span style='color:#d97706;'>[Đang thuê]</span>" : "<span style='color:#dc2626;'>[Bảo trì]</span>");
                    sb.append("&bull; ").append(st).append(" <strong>").append(e.getCode()).append(" - ").append(e.getName())
                      .append("</strong>: ").append(formatVnd(e.getDailyRate())).append("/ngày<br>");
                }
            }
            reply = count > 0 ? ("🔍 Tìm thấy <strong>" + count + " thiết bị</strong>:<br>" + sb)
                              : "Không tìm thấy thiết bị khớp từ khóa. Bạn thử gõ: <em>Sony, Canon, DJI, Lens, hoặc Máy rảnh</em>.";
        } else if (containsAny(lower, "quy định", "cọc", "tối đa", "chính sách")) {
            reply = "📋 <strong>Quy định hiện hành tại " + getString(KEY_SHOP_NAME, "ProCam Studio") + ":</strong><br>"
                    + "&bull; Thuê tối đa: <strong>" + getInt(KEY_MAX_RENTAL_DAYS, 14) + " ngày/phiếu</strong><br>"
                    + "&bull; Phí trả trễ: <strong>" + getInt(KEY_LATE_FEE_PERCENT, 150) + "% giá thuê/ngày</strong><br>"
                    + "&bull; Hotline: <strong>" + getString(KEY_SHOP_PHONE, "0909 888 999") + "</strong>";
        } else {
            reply = "Xin chào! Mình là <strong>Trợ lý AI ProCam</strong> 🤖.<br>"
                    + "Kho hiện có <strong>" + availableEquipments.size() + "/" + allEquipments.size() + " máy sẵn sàng</strong> và <strong>" + overdueOrders.size() + " phiếu quá hạn</strong>.<br>"
                    + "Bạn hãy bấm các nút gợi ý bên dưới hoặc nhập tên máy (VD: <em>Sony, Canon, Tư vấn combo, Quá hạn</em>) để tra cứu nhanh nhé!";
        }

        Map<String, Object> res = new HashMap<>();
        res.put("reply", reply);
        return res;
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) return true;
        }
        return false;
    }

    private String formatVnd(java.math.BigDecimal amount) {
        if (amount == null) return "0 đ";
        return java.text.NumberFormat.getInstance(new Locale("vi", "VN")).format(amount.longValue()) + " đ";
    }
}
