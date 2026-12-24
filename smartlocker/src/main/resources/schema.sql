IF OBJECT_ID(N'dbo.Users', N'U') IS NULL
CREATE TABLE dbo.Users (
    user_id INT IDENTITY PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    full_name NVARCHAR(100) NOT NULL,
    phone VARCHAR(20) NULL,
    password_hash VARCHAR(100) NOT NULL,
    user_role VARCHAR(10) NOT NULL CHECK (user_role IN ('CUSTOMER','ADMIN'))
);

IF OBJECT_ID(N'dbo.Areas', N'U') IS NULL
CREATE TABLE dbo.Areas (
    area_id INT IDENTITY PRIMARY KEY,
    area_name NVARCHAR(150) NOT NULL UNIQUE,
    address NVARCHAR(255) NOT NULL
);

IF OBJECT_ID(N'dbo.LockerTypes', N'U') IS NULL
CREATE TABLE dbo.LockerTypes (
    type_id INT IDENTITY PRIMARY KEY,
    type_name VARCHAR(5) NOT NULL UNIQUE CHECK (type_name IN ('S','M','L')),
    description NVARCHAR(100) NOT NULL,
    price_per_hour DECIMAL(10,2) NOT NULL CHECK (price_per_hour > 0),
    overdue_per_hour DECIMAL(10,2) NOT NULL CHECK (overdue_per_hour >= 0)
);

IF OBJECT_ID(N'dbo.Cabinets', N'U') IS NULL
CREATE TABLE dbo.Cabinets (
    cabinet_id INT IDENTITY PRIMARY KEY,
    area_id INT NOT NULL REFERENCES dbo.Areas(area_id),
    cabinet_name NVARCHAR(100) NOT NULL,
    address NVARCHAR(255) NOT NULL,
    layout VARCHAR(10) NOT NULL CHECK (layout IN ('MIXED','UNIFORM')),
    CONSTRAINT UQ_CabinetArea UNIQUE (cabinet_id, area_id),
    CONSTRAINT UQ_CabinetName UNIQUE (area_id, cabinet_name)
);

IF OBJECT_ID(N'dbo.Lockers', N'U') IS NULL
CREATE TABLE dbo.Lockers (
    locker_id INT IDENTITY(100,1) PRIMARY KEY,
    area_id INT NOT NULL REFERENCES dbo.Areas(area_id),
    type_id INT NOT NULL REFERENCES dbo.LockerTypes(type_id),
    locker_code VARCHAR(50) NOT NULL,
    status VARCHAR(15) NOT NULL DEFAULT 'AVAILABLE' CHECK (status IN ('AVAILABLE','OCCUPIED','MAINTENANCE')),
    archived BIT NOT NULL DEFAULT 0,
    CONSTRAINT UQ_LockerCode UNIQUE (area_id, locker_code)
);

IF COL_LENGTH('dbo.Lockers', 'cabinet_id') IS NULL
ALTER TABLE dbo.Lockers ADD cabinet_id INT NULL, cabinet_position TINYINT NULL,
    CONSTRAINT FK_LockerCabinet FOREIGN KEY (cabinet_id, area_id) REFERENCES dbo.Cabinets(cabinet_id, area_id),
    CONSTRAINT CK_LockerCabinetPosition CHECK (
        (cabinet_id IS NULL AND cabinet_position IS NULL) OR
        (cabinet_id IS NOT NULL AND cabinet_position IS NOT NULL AND cabinet_position BETWEEN 1 AND 11)
    );

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UX_ActiveCabinetPosition' AND object_id = OBJECT_ID('dbo.Lockers'))
CREATE UNIQUE INDEX UX_ActiveCabinetPosition ON dbo.Lockers(cabinet_id, cabinet_position)
    WHERE cabinet_id IS NOT NULL AND archived = 0;

IF OBJECT_ID(N'dbo.Bookings', N'U') IS NULL
CREATE TABLE dbo.Bookings (
    booking_id INT IDENTITY PRIMARY KEY,
    user_id INT NOT NULL REFERENCES dbo.Users(user_id),
    locker_id INT NOT NULL REFERENCES dbo.Lockers(locker_id),
    checkout_token CHAR(36) NOT NULL,
    locker_code VARCHAR(50) NOT NULL,
    area_name NVARCHAR(150) NOT NULL,
    locker_size VARCHAR(5) NOT NULL,
    start_time DATETIME2(3) NOT NULL,
    end_time DATETIME2(3) NOT NULL,
    created_at DATETIME2(3) NOT NULL,
    opened_at DATETIME2(3) NULL,
    closed_at DATETIME2(3) NULL,
    hourly_rate DECIMAL(10,2) NOT NULL,
    overdue_rate DECIMAL(10,2) NOT NULL,
    total_amount DECIMAL(12,2) NOT NULL CHECK (total_amount >= 0),
    status VARCHAR(15) NOT NULL CHECK (status IN ('CONFIRMED','OPENED','OVERDUE','COMPLETED','CANCELLED','FORCED')),
    CONSTRAINT UQ_BookingCheckout UNIQUE (user_id, locker_id, checkout_token),
    CONSTRAINT CK_BookingPeriod CHECK (end_time > start_time)
);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_BookingLockerPeriod' AND object_id = OBJECT_ID('dbo.Bookings'))
CREATE INDEX IX_BookingLockerPeriod ON dbo.Bookings(locker_id, status, start_time, end_time);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_BookingUser' AND object_id = OBJECT_ID('dbo.Bookings'))
CREATE INDEX IX_BookingUser ON dbo.Bookings(user_id, booking_id DESC);

IF OBJECT_ID(N'dbo.AccessCodes', N'U') IS NULL
CREATE TABLE dbo.AccessCodes (
    code_id INT IDENTITY PRIMARY KEY,
    booking_id INT NOT NULL REFERENCES dbo.Bookings(booking_id),
    otp_hash VARCHAR(100) NOT NULL,
    qr_token_hash CHAR(64) NOT NULL UNIQUE,
    expires_at DATETIME2(3) NOT NULL,
    revoked_at DATETIME2(3) NULL,
    used_at DATETIME2(3) NULL,
    failed_attempts INT NOT NULL DEFAULT 0
);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UX_ActiveAccessCode' AND object_id = OBJECT_ID('dbo.AccessCodes'))
CREATE UNIQUE INDEX UX_ActiveAccessCode ON dbo.AccessCodes(booking_id) WHERE revoked_at IS NULL;

IF OBJECT_ID(N'dbo.Payments', N'U') IS NULL
CREATE TABLE dbo.Payments (
    payment_id INT IDENTITY PRIMARY KEY,
    booking_id INT NOT NULL REFERENCES dbo.Bookings(booking_id),
    payment_type VARCHAR(15) NOT NULL CHECK (payment_type IN ('RENTAL','EXTENSION','OVERDUE','REFUND')),
    amount DECIMAL(19,2) NOT NULL CHECK (amount >= 0),
    status VARCHAR(15) NOT NULL CHECK (status = 'SUCCESS'),
    paid_at DATETIME2(3) NOT NULL
);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'IX_PaymentDate' AND object_id = OBJECT_ID('dbo.Payments'))
CREATE INDEX IX_PaymentDate ON dbo.Payments(paid_at) INCLUDE (booking_id, payment_type, amount);

IF OBJECT_ID(N'dbo.BookingExtensions', N'U') IS NULL
CREATE TABLE dbo.BookingExtensions (
    extension_id INT IDENTITY PRIMARY KEY,
    booking_id INT NOT NULL REFERENCES dbo.Bookings(booking_id),
    old_end_time DATETIME2(3) NOT NULL,
    new_end_time DATETIME2(3) NOT NULL,
    fee DECIMAL(12,2) NOT NULL,
    created_at DATETIME2(3) NOT NULL
);

IF OBJECT_ID(N'dbo.AccessLogs', N'U') IS NULL
CREATE TABLE dbo.AccessLogs (
    log_id INT IDENTITY PRIMARY KEY,
    booking_id INT NOT NULL REFERENCES dbo.Bookings(booking_id),
    actor_id INT NULL REFERENCES dbo.Users(user_id),
    action VARCHAR(30) NOT NULL,
    detail NVARCHAR(500) NOT NULL,
    created_at DATETIME2(3) NOT NULL
);

IF OBJECT_ID(N'dbo.BankPayments', N'U') IS NULL
CREATE TABLE dbo.BankPayments (
    order_code BIGINT PRIMARY KEY,
    user_id INT NOT NULL REFERENCES dbo.Users(user_id),
    locker_id INT NOT NULL REFERENCES dbo.Lockers(locker_id),
    checkout_token CHAR(36) NOT NULL,
    start_time DATETIME2(3) NOT NULL,
    expires_at DATETIME2(3) NOT NULL,
    hours INT NOT NULL CHECK (hours BETWEEN 1 AND 12),
    immediate BIT NOT NULL,
    amount BIGINT NOT NULL CHECK (amount > 0),
    hourly_rate DECIMAL(10,2) NOT NULL,
    overdue_rate DECIMAL(10,2) NOT NULL,
    provider_link VARCHAR(80) NULL,
    qr_payload NVARCHAR(2048) NULL,
    paid_amount BIGINT NULL,
    booking_id INT NULL REFERENCES dbo.Bookings(booking_id),
    state VARCHAR(15) NOT NULL CHECK (state IN ('PENDING','BOOKED','CLOSED','REVIEW')),
    active BIT NOT NULL,
    CONSTRAINT UQ_BankCheckout UNIQUE (user_id, locker_id, checkout_token)
);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UX_BankLockerHold' AND object_id = OBJECT_ID('dbo.BankPayments'))
CREATE UNIQUE INDEX UX_BankLockerHold ON dbo.BankPayments(locker_id) WHERE active = 1;

IF COL_LENGTH('dbo.BankPayments', 'duration_minutes') IS NULL
ALTER TABLE dbo.BankPayments ADD duration_minutes INT NULL CHECK (duration_minutes BETWEEN 10 AND 720);

-- booking_id is the result of a successful payment. A follow-up charge targets an existing booking.
IF COL_LENGTH('dbo.BankPayments', 'purpose') IS NULL
ALTER TABLE dbo.BankPayments ADD purpose VARCHAR(15) NOT NULL DEFAULT 'RENTAL'
    CHECK (purpose IN ('RENTAL','EXTENSION','OVERDUE'));

IF COL_LENGTH('dbo.BankPayments', 'target_booking_id') IS NULL
ALTER TABLE dbo.BankPayments ADD target_booking_id INT NULL REFERENCES dbo.Bookings(booking_id);

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = 'UX_BankPendingCharge' AND object_id = OBJECT_ID('dbo.BankPayments'))
CREATE UNIQUE INDEX UX_BankPendingCharge ON dbo.BankPayments(target_booking_id)
    WHERE target_booking_id IS NOT NULL AND state = 'PENDING';

IF OBJECT_ID(N'dbo.SupportTickets', N'U') IS NULL
CREATE TABLE dbo.SupportTickets (
    ticket_id INT IDENTITY PRIMARY KEY,
    user_id INT NOT NULL REFERENCES dbo.Users(user_id),
    booking_id INT NULL REFERENCES dbo.Bookings(booking_id),
    category NVARCHAR(60) NOT NULL,
    status VARCHAR(15) NOT NULL CHECK (status IN ('OPEN','PROCESSING','ANSWERED','CLOSED')),
    updated_at DATETIME2(3) NOT NULL
);

IF OBJECT_ID(N'dbo.SupportMessages', N'U') IS NULL
CREATE TABLE dbo.SupportMessages (
    message_id INT IDENTITY PRIMARY KEY,
    ticket_id INT NOT NULL REFERENCES dbo.SupportTickets(ticket_id),
    author_id INT NOT NULL REFERENCES dbo.Users(user_id),
    body NVARCHAR(2000) NOT NULL,
    created_at DATETIME2(3) NOT NULL
);

IF OBJECT_ID(N'dbo.RentalAlerts', N'U') IS NULL
CREATE TABLE dbo.RentalAlerts (
    booking_id INT PRIMARY KEY REFERENCES dbo.Bookings(booking_id),
    email NVARCHAR(254) NULL,
    endpoint VARCHAR(2048) NULL,
    client_key VARCHAR(100) NULL,
    auth_key VARCHAR(32) NULL,
    email_sent VARCHAR(60) NULL,
    push_sent VARCHAR(60) NULL,
    email_event INT NOT NULL DEFAULT 0,
    push_event INT NOT NULL DEFAULT 0
);
