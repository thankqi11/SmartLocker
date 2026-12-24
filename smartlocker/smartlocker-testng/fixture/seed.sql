SET NOCOUNT ON; SET XACT_ABORT ON; BEGIN TRANSACTION; IF (SELECT COUNT(*) FROM dbo.Users)<>3 OR NOT EXISTS(SELECT 1 FROM dbo.Users WHERE user_id=1003 AND user_role='CUSTOMER') OR EXISTS(SELECT 1 FROM dbo.Areas) THROW 50000, 'Requires an empty isolated copy', 1;
SET IDENTITY_INSERT dbo.Areas ON;
INSERT dbo.Areas(area_id,area_name,address) VALUES(N'1',N'Bãi biển Quy Nhơn',N'Đường Xuân Diệu, Quy Nhơn');
INSERT dbo.Areas(area_id,area_name,address) VALUES(N'2',N'Quảng trường Nguyễn Tất Thành',N'Đường Nguyễn Tất Thành, Quy Nhơn');
SET IDENTITY_INSERT dbo.Areas OFF;
SET IDENTITY_INSERT dbo.Cabinets ON;
INSERT dbo.Cabinets(cabinet_id,area_id,cabinet_name,address,layout) VALUES(N'1',N'1',N'Cụm A1',N'Quảng trường Tượng đài Chiến Thắng, đường Xuân Diệu, Quy Nhơn',N'MIXED');
INSERT dbo.Cabinets(cabinet_id,area_id,cabinet_name,address,layout) VALUES(N'2',N'1',N'Cụm A2',N'Công viên Mũi Tấn, đường Xuân Diệu, Quy Nhơn',N'UNIFORM');
INSERT dbo.Cabinets(cabinet_id,area_id,cabinet_name,address,layout) VALUES(N'3',N'2',N'Cụm B1',N'Tượng đài Nguyễn Sinh Sắc – Nguyễn Tất Thành, đường Nguyễn Tất Thành, Quy Nhơn',N'UNIFORM');
SET IDENTITY_INSERT dbo.Cabinets OFF;
SET IDENTITY_INSERT dbo.Lockers ON;
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'100',N'1',N'1',N'1',N'AVAILABLE',N'1',N'1',N'4');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'101',N'1',N'1',N'A-01',N'OCCUPIED',N'0',N'1',N'2');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'102',N'1',N'2',N'A-02',N'OCCUPIED',N'0',N'1',N'1');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'103',N'1',N'3',N'A-03',N'OCCUPIED',N'0',N'1',N'9');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'104',N'1',N'1',N'A-04',N'OCCUPIED',N'0',N'1',N'3');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'105',N'1',N'2',N'A-05',N'AVAILABLE',N'1',N'1',N'6');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'106',N'1',N'3',N'A-06',N'AVAILABLE',N'1',N'1',N'10');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'107',N'1',N'1',N'A-07',N'AVAILABLE',N'1',N'1',N'4');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'108',N'1',N'2',N'A-08',N'MAINTENANCE',N'0',N'1',N'7');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'109',N'1',N'3',N'A-09',N'AVAILABLE',N'0',N'2',N'10');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'110',N'1',N'1',N'A-10',N'OCCUPIED',N'0',N'1',N'5');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'111',N'1',N'2',N'A-11',N'AVAILABLE',N'1',N'1',N'8');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'112',N'1',N'3',N'A-12',N'AVAILABLE',N'0',N'2',N'11');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'113',N'1',N'1',N'A-13',N'AVAILABLE',N'0',N'2',N'1');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'114',N'1',N'1',N'A-14',N'AVAILABLE',N'0',N'2',N'2');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'115',N'1',N'1',N'A-15',N'AVAILABLE',N'0',N'2',N'3');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'116',N'1',N'1',N'A-16',N'AVAILABLE',N'0',N'2',N'4');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'117',N'1',N'1',N'A-17',N'AVAILABLE',N'0',N'2',N'5');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'118',N'1',N'1',N'A-18',N'AVAILABLE',N'0',N'2',N'6');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'119',N'1',N'2',N'A-19',N'AVAILABLE',N'0',N'2',N'7');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'120',N'1',N'2',N'A-20',N'AVAILABLE',N'0',N'2',N'8');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'121',N'1',N'2',N'A-21',N'AVAILABLE',N'0',N'2',N'9');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'122',N'2',N'1',N'B-01',N'AVAILABLE',N'0',N'3',N'1');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'123',N'2',N'2',N'B-02',N'AVAILABLE',N'0',N'3',N'7');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'124',N'2',N'3',N'B-03',N'AVAILABLE',N'0',N'3',N'10');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'125',N'2',N'1',N'B-04',N'AVAILABLE',N'0',N'3',N'2');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'126',N'2',N'2',N'B-05',N'AVAILABLE',N'0',N'3',N'8');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'127',N'2',N'3',N'B-06',N'AVAILABLE',N'0',N'3',N'11');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'128',N'2',N'1',N'B-07',N'OCCUPIED',N'0',N'3',N'3');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'129',N'2',N'2',N'B-08',N'MAINTENANCE',N'0',N'3',N'9');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'130',N'2',N'1',N'B-09',N'AVAILABLE',N'0',N'3',N'4');
INSERT dbo.Lockers(locker_id,area_id,type_id,locker_code,status,archived,cabinet_id,cabinet_position) VALUES(N'131',N'2',N'1',N'B-10',N'AVAILABLE',N'0',N'3',N'5');
SET IDENTITY_INSERT dbo.Lockers OFF;
SET IDENTITY_INSERT dbo.Bookings ON;
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'1',N'2',N'128',CONVERT(varchar(36),NEWID()),N'B-07',N'Quảng trường Nguyễn Tất Thành',N'S',N'2026-11-26 16:18:38.791',N'2026-11-26 17:18:38.791',N'2026-11-26 16:18:38.791',N'2026-11-26 16:18:38.791',NULL,N'10000.00',N'15000.00',N'10000.00',N'OVERDUE');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'2',N'1003',N'105',CONVERT(varchar(36),NEWID()),N'A-05',N'Bãi biển Quy Nhơn',N'M',N'2026-11-29 06:37:39.243',N'2026-11-29 07:37:39.243',N'2026-11-29 06:37:39.243',N'2026-11-29 06:37:39.243',N'2026-11-29 06:39:09.848',N'15000.00',N'20000.00',N'15000.00',N'COMPLETED');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'1002',N'1003',N'101',CONVERT(varchar(36),NEWID()),N'A-01',N'Bãi biển Quy Nhơn',N'S',N'2026-11-29 13:57:12.052',N'2026-11-29 14:57:12.052',N'2026-11-29 13:57:12.052',N'2026-11-29 13:57:12.052',NULL,N'10000.00',N'15000.00',N'10000.00',N'OVERDUE');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'2002',N'1003',N'104',CONVERT(varchar(36),NEWID()),N'A-04',N'Bãi biển Quy Nhơn',N'S',N'2026-11-29 14:13:24.122',N'2026-11-29 15:13:24.122',N'2026-11-29 14:13:24.122',N'2026-11-29 14:13:24.122',NULL,N'10000.00',N'15000.00',N'10000.00',N'OVERDUE');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'2003',N'1003',N'103',CONVERT(varchar(36),NEWID()),N'A-03',N'Bãi biển Quy Nhơn',N'L',N'2026-11-29 14:30:52.222',N'2026-11-29 15:30:52.222',N'2026-11-29 14:30:52.222',N'2026-11-29 14:30:52.222',NULL,N'22000.00',N'30000.00',N'22000.00',N'OVERDUE');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'2004',N'1003',N'102',CONVERT(varchar(36),NEWID()),N'A-02',N'Bãi biển Quy Nhơn',N'M',N'2026-11-29 15:02:24.011',N'2026-11-29 16:02:24.011',N'2026-11-29 15:02:24.011',N'2026-11-29 15:02:24.011',NULL,N'15000.00',N'20000.00',N'15000.00',N'OVERDUE');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'2005',N'1003',N'110',CONVERT(varchar(36),NEWID()),N'A-10',N'Bãi biển Quy Nhơn',N'S',N'2026-11-29 15:12:45.686',N'2026-11-29 16:12:45.686',N'2026-11-29 15:12:45.686',N'2026-11-29 15:12:45.686',NULL,N'10000.00',N'15000.00',N'10000.00',N'OVERDUE');
INSERT dbo.Bookings(booking_id,user_id,locker_id,checkout_token,locker_code,area_name,locker_size,start_time,end_time,created_at,opened_at,closed_at,hourly_rate,overdue_rate,total_amount,status) VALUES(N'3003',N'1003',N'122',CONVERT(varchar(36),NEWID()),N'B-01',N'Quảng trường Nguyễn Tất Thành',N'S',N'2026-12-05 09:51:19.384',N'2026-12-05 10:51:19.384',N'2026-12-05 09:51:19.384',N'2026-12-05 09:51:19.384',N'2026-12-05 09:52:26.562',N'10000.00',N'15000.00',N'10000.00',N'COMPLETED');
SET IDENTITY_INSERT dbo.Bookings OFF;
SET IDENTITY_INSERT dbo.Payments ON;
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'1',N'1',N'RENTAL',N'10000.00',N'SUCCESS',N'2026-11-26 16:18:38.791');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'2',N'2',N'RENTAL',N'15000.00',N'SUCCESS',N'2026-11-29 06:37:39.243');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'1002',N'1002',N'RENTAL',N'10000.00',N'SUCCESS',N'2026-11-29 13:57:12.052');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'2002',N'2002',N'RENTAL',N'10000.00',N'SUCCESS',N'2026-11-29 14:13:24.122');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'2003',N'2003',N'RENTAL',N'22000.00',N'SUCCESS',N'2026-11-29 14:30:52.222');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'2004',N'2004',N'RENTAL',N'15000.00',N'SUCCESS',N'2026-11-29 15:02:24.011');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'2005',N'2005',N'RENTAL',N'10000.00',N'SUCCESS',N'2026-11-29 15:12:45.686');
INSERT dbo.Payments(payment_id,booking_id,payment_type,amount,status,paid_at) VALUES(N'3002',N'3003',N'RENTAL',N'10000.00',N'SUCCESS',N'2026-12-05 09:51:19.384');
SET IDENTITY_INSERT dbo.Payments OFF;
-- Snapshot of the five bank requests. Synthetic identifiers replace all provider references.
INSERT dbo.BankPayments(order_code,user_id,locker_id,checkout_token,start_time,expires_at,hours,duration_minutes,
    immediate,amount,hourly_rate,overdue_rate,paid_amount,booking_id,state,active)
SELECT -v.id,1003,v.lid,COALESCE(b.checkout_token,CONVERT(varchar(36),NEWID())),DATEADD(hour,-7,v.st),
       DATEADD(minute,-410,v.st),1,v.mins,1,v.amt,IIF(v.lid=102,15000,10000),IIF(v.lid=102,20000,15000),
       IIF(v.bid IS NULL,0,v.amt),v.bid,IIF(v.bid IS NULL,'CLOSED','BOOKED'),0
FROM (VALUES (1,102,2004,15000,CAST('2026-11-29T21:58:17' AS datetime2),NULL),
             (2,110,2005,10000,'2026-11-29T22:12:00',NULL),
             (3,122,3003,10000,'2026-12-05T16:51:06',60),
             (4,115,NULL,10000,'2026-12-11T20:27:55',60),
             (5,130,NULL,1667,'2026-12-05T16:49:26',10)) v(id,lid,bid,amt,st,mins)
LEFT JOIN dbo.Bookings b ON v.bid=b.booking_id;
COMMIT; SELECT COUNT(*) n FROM dbo.Lockers; SELECT COUNT(*) bookings FROM dbo.Bookings; SELECT SUM(amount) total FROM dbo.Payments;