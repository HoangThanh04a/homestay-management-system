-- =====================================================
-- MIGRATION: Thêm các trường quản lý cho bảng bookings
-- =====================================================

-- Thêm cột notes (ghi chú từ admin)
ALTER TABLE bookings 
ADD COLUMN IF NOT EXISTS notes TEXT NULL 
COMMENT 'Ghi chú từ admin về booking';

-- Thêm cột cancellation_reason (lý do hủy)
ALTER TABLE bookings 
ADD COLUMN IF NOT EXISTS cancellation_reason TEXT NULL 
COMMENT 'Lý do hủy booking';

-- Thêm cột cancelled_by (ID người hủy)
ALTER TABLE bookings 
ADD COLUMN IF NOT EXISTS cancelled_by BIGINT NULL 
COMMENT 'ID của người hủy (admin hoặc user)';

-- Thêm cột cancelled_at (thời gian hủy)
ALTER TABLE bookings 
ADD COLUMN IF NOT EXISTS cancelled_at DATETIME NULL 
COMMENT 'Thời gian hủy booking';

-- Thêm index cho cancelled_by để tối ưu query
CREATE INDEX IF NOT EXISTS idx_bookings_cancelled_by 
ON bookings(cancelled_by);

-- Thêm index cho cancelled_at
CREATE INDEX IF NOT EXISTS idx_bookings_cancelled_at 
ON bookings(cancelled_at);

-- =====================================================
-- VERIFY
-- =====================================================

-- Kiểm tra các cột đã được thêm
SELECT 
    COLUMN_NAME,
    DATA_TYPE,
    IS_NULLABLE,
    COLUMN_COMMENT
FROM information_schema.COLUMNS 
WHERE TABLE_SCHEMA = DATABASE() 
  AND TABLE_NAME = 'bookings'
  AND COLUMN_NAME IN ('notes', 'cancellation_reason', 'cancelled_by', 'cancelled_at')
ORDER BY ORDINAL_POSITION;

-- Kiểm tra indexes
SHOW INDEX FROM bookings 
WHERE Key_name IN ('idx_bookings_cancelled_by', 'idx_bookings_cancelled_at');

-- =====================================================
-- ROLLBACK (NẾU CẦN)
-- =====================================================

-- Xóa các cột đã thêm (CẢNH BÁO: Sẽ mất dữ liệu)
-- ALTER TABLE bookings DROP COLUMN IF EXISTS notes;
-- ALTER TABLE bookings DROP COLUMN IF EXISTS cancellation_reason;
-- ALTER TABLE bookings DROP COLUMN IF EXISTS cancelled_by;
-- ALTER TABLE bookings DROP COLUMN IF EXISTS cancelled_at;
-- DROP INDEX IF EXISTS idx_bookings_cancelled_by ON bookings;
-- DROP INDEX IF EXISTS idx_bookings_cancelled_at ON bookings;
