-- =====================================================
-- SCRIPT TẠO BẢNG MESSAGES CHO HỆ THỐNG NHẮN TIN
-- =====================================================

-- Tạo bảng messages
CREATE TABLE IF NOT EXISTS messages (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    sender_id BIGINT NOT NULL,
    receiver_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    is_read BOOLEAN DEFAULT FALSE NOT NULL,
    type VARCHAR(50) NOT NULL DEFAULT 'USER_TO_USER',
    booking_id BIGINT NULL,
    homestay_id BIGINT NULL,
    read_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    -- Foreign Keys
    CONSTRAINT fk_message_sender FOREIGN KEY (sender_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_message_receiver FOREIGN KEY (receiver_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_message_booking FOREIGN KEY (booking_id) REFERENCES bookings(id) ON DELETE SET NULL,
    CONSTRAINT fk_message_homestay FOREIGN KEY (homestay_id) REFERENCES homestays(id) ON DELETE SET NULL,
    
    -- Indexes for performance
    INDEX idx_sender (sender_id),
    INDEX idx_receiver (receiver_id),
    INDEX idx_created_at (created_at),
    INDEX idx_is_read (is_read),
    INDEX idx_type (type),
    INDEX idx_booking (booking_id),
    INDEX idx_homestay (homestay_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Thêm comment cho bảng
ALTER TABLE messages COMMENT = 'Bảng lưu trữ tin nhắn giữa các người dùng trong hệ thống';

-- =====================================================
-- DỮ LIỆU MẪU (OPTIONAL)
-- =====================================================

-- Tin nhắn mẫu từ admin đến user
INSERT INTO messages (sender_id, receiver_id, content, type, is_read, created_at, updated_at) 
VALUES 
    (1, 2, 'Chào mừng bạn đến với hệ thống Homestay Booking!', 'ADMIN_TO_USER', false, NOW(), NOW()),
    (1, 3, 'Tài khoản homestay của bạn đã được kích hoạt.', 'ADMIN_TO_USER', true, NOW(), NOW());

-- Tin nhắn mẫu giữa user và host
INSERT INTO messages (sender_id, receiver_id, content, type, is_read, created_at, updated_at) 
VALUES 
    (2, 3, 'Xin chào, tôi muốn hỏi về phòng của bạn.', 'USER_TO_HOST', true, NOW(), NOW()),
    (3, 2, 'Dạ, bạn cần hỏi gì ạ?', 'HOST_TO_USER', false, NOW(), NOW());

-- =====================================================
-- VERIFY
-- =====================================================

-- Kiểm tra bảng đã được tạo
SELECT 
    TABLE_NAME,
    TABLE_ROWS,
    CREATE_TIME,
    TABLE_COMMENT
FROM information_schema.TABLES 
WHERE TABLE_SCHEMA = DATABASE() 
  AND TABLE_NAME = 'messages';

-- Kiểm tra các cột
SELECT 
    COLUMN_NAME,
    DATA_TYPE,
    IS_NULLABLE,
    COLUMN_DEFAULT,
    COLUMN_COMMENT
FROM information_schema.COLUMNS 
WHERE TABLE_SCHEMA = DATABASE() 
  AND TABLE_NAME = 'messages'
ORDER BY ORDINAL_POSITION;

-- Kiểm tra foreign keys
SELECT 
    CONSTRAINT_NAME,
    COLUMN_NAME,
    REFERENCED_TABLE_NAME,
    REFERENCED_COLUMN_NAME
FROM information_schema.KEY_COLUMN_USAGE 
WHERE TABLE_SCHEMA = DATABASE() 
  AND TABLE_NAME = 'messages'
  AND REFERENCED_TABLE_NAME IS NOT NULL;

-- =====================================================
-- ROLLBACK (NẾU CẦN)
-- =====================================================

-- Xóa bảng messages (CẢNH BÁO: Sẽ mất toàn bộ dữ liệu)
-- DROP TABLE IF EXISTS messages;
