# Dự Án Hệ Thống Đặt Phòng Homestay (TripAI)

## 📌 Tổng Quan Dự Án
Dự án là một nền tảng web hiện đại cho phép người dùng tìm kiếm, đặt phòng Homestay và quản lý hoạt động kinh doanh lưu trú. Hệ thống được xây dựng với mục tiêu mang lại trải nghiệm tiện lợi, an toàn và thông minh nhờ tích hợp AI.

---

## 💼 Vai Trò Phân Tích Nghiệp Vụ (Business Analyst - BA)

BA đã đóng vai trò then chốt trong việc định hình sản phẩm, từ khâu khảo sát nhu cầu đến thiết kế chi tiết luồng nghiệp vụ. Các công việc chính bao gồm:

### 1. Phân Tích & Thiết Kế Luồng Người Dùng (User Flows)
- **Hệ thống phân quyền đa vai trò:** Xác định và đặc tả 3 vai trò chính: **Admin** (Quản trị hệ thống), **Host** (Chủ Homestay), và **User** (Khách hàng).
- **Luồng Đặt Phòng & Thanh Toán:** Thiết kế quy trình đặt phòng từ lúc tìm kiếm, chọn phòng, áp dụng mã giảm giá đến thanh toán trực tuyến (tích hợp VNPAY) và xác nhận.
- **Nâng Cấp Tài Khoản:** Xây dựng quy trình nghiệp vụ cho phép người dùng phổ thông gửi yêu cầu nâng cấp lên tài khoản Chủ Homestay, có sự phê duyệt của Admin.

### 2. Quản Lý Khuyến Mãi & Doanh Thu
- Đặc tả logic tính toán giá phòng động, bao gồm giá gốc, giá sau giảm giá (Promotion) và phí dịch vụ.
- Thiết kế hệ thống báo cáo doanh thu trực quan cho Chủ Homestay theo thời gian thực.

### 3. Tích Hợp Công Nghệ Thông Minh
- **AI Chatbot:** Đề xuất và đặc tả tính năng hỗ trợ khách hàng bằng AI (Gemini API) để tìm kiếm phòng bằng ngôn ngữ tự nhiên.
- **Dự báo thời tiết:** Tích hợp tính năng xem thời tiết tại địa điểm du lịch để hỗ trợ quyết định đặt phòng của khách.

### 4. Đảm Bảo Chất Lượng & Tài Liệu
- Viết User Stories và tiêu chí chấp nhận (Acceptance Criteria) cho từng tính năng.
- Phối hợp chặt chẽ với Frontend và Backend để đảm bảo sản phẩm đúng với yêu cầu nghiệp vụ.

---

## 🎨 Vai Trò Phát Triển Giao Diện (Frontend Developer)

Frontend Developer đã hiện thực hóa các yêu cầu nghiệp vụ thành một giao diện người dùng (UI) mượt mà, chuyên nghiệp và có tính tương tác cao.

### 1. Thiết Kế Giao Diện Hiện Đại (UI/UX)
- **Responsive Design:** Sử dụng **Bootstrap 5** kết hợp CSS tùy chỉnh để đảm bảo website hiển thị hoàn hảo trên mọi thiết bị (Desktop, Tablet, Mobile).
- **Aesthetic Excellence:** Áp dụng các phong cách thiết kế hiện đại như Glassmorphism (hiệu ứng kính mờ), gradients mềm mại và các góc bo tròn tinh tế.
- **Micro-animations:** Thêm các hiệu ứng chuyển cảnh, hover effects và loading states để tăng trải nghiệm người dùng.

### 2. Phát Triển Dashboard Chuyên Sâu
- **Admin Dashboard:** Xây dựng giao diện quản lý tổng thể với các biểu đồ thống kê, bảng dữ liệu (DataTables) hỗ trợ lọc và tìm kiếm nhanh.
- **Host Portal:** Giao diện quản lý danh sách phòng, trạng thái đặt phòng (Booked/Available) và cập nhật thông tin Homestay trực quan.
- **User Profile:** Không gian cá nhân hóa để quản lý lịch sử đặt phòng, đánh giá (Review) và tin nhắn.

### 3. Tương Tác Cương Chế & Logic Phía Client
- **Thymeleaf Integration:** Kết hợp chặt chẽ với Spring Boot để render dữ liệu động từ server-side một cách an toàn và nhanh chóng.
- **Google OAuth2:** Tích hợp nút đăng nhập bằng Google, tối giản hóa quy trình đăng ký/đăng nhập cho người dùng.
- **AI Chat Interface:** Phát triển giao diện trò chuyện thời gian thực, hiển thị kết quả tìm kiếm Homestay ngay trong khung chat dưới dạng card sinh động.

### 4. Tối Ưu Hóa Hiệu Năng & SEO
- Cấu trúc HTML ngữ nghĩa (Semantic HTML) giúp tối ưu hóa công cụ tìm kiếm.
- Tối ưu kích thước hình ảnh và sử dụng lazy loading để tăng tốc độ tải trang.
- Quản lý trạng thái UI linh hoạt (ví dụ: hiển thị nút Approve/Reject dựa trên trạng thái yêu cầu nâng cấp).

---

## 🛠 Công Nghệ Sử Dụng
- **Frontend:** HTML5, CSS3, JavaScript, Bootstrap 5, Thymeleaf, FontAwesome, Google Fonts.
- **Backend:** Java Spring Boot, Spring Security, MySQL.
- **AI:** Gemini AI API.
- **Thanh toán:** VNPAY Sandbox.
