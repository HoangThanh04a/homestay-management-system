-- Script để xóa các bảng không sử dụng
-- Chạy script này trong SQL Server Management Studio hoặc công cụ tương tự

-- Xóa bảng booking_services (liên kết giữa booking và service)
IF OBJECT_ID('booking_services', 'U') IS NOT NULL
    DROP TABLE booking_services;

-- Xóa bảng services
IF OBJECT_ID('services', 'U') IS NOT NULL
    DROP TABLE services;

-- Xóa bảng favorites
IF OBJECT_ID('favorites', 'U') IS NOT NULL
    DROP TABLE favorites;

-- Xóa bảng notifications
IF OBJECT_ID('notifications', 'U') IS NOT NULL
    DROP TABLE notifications;

-- Xóa bảng reports
IF OBJECT_ID('reports', 'U') IS NOT NULL
    DROP TABLE reports;

-- Xóa bảng room_amenities (nếu tồn tại - bảng join cho ManyToMany)
IF OBJECT_ID('room_amenities', 'U') IS NOT NULL
    DROP TABLE room_amenities;

-- Xóa bảng season_prices (nếu tồn tại)
IF OBJECT_ID('season_prices', 'U') IS NOT NULL
    DROP TABLE season_prices;

-- Xóa bảng seasonal_prices (nếu tồn tại)
IF OBJECT_ID('seasonal_prices', 'U') IS NOT NULL
    DROP TABLE seasonal_prices;

PRINT 'Đã xóa thành công các bảng không sử dụng!';
