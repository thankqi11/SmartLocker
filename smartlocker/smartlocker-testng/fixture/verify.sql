SET NOCOUNT ON;
SELECT locker_id,locker_code,cabinet_position,archived FROM dbo.Lockers WHERE locker_id IN (128,130,131,132);
SELECT booking_id,locker_code,status FROM dbo.Bookings WHERE booking_id<=3003 ORDER BY booking_id;
SELECT b.booking_id,b.locker_id,b.locker_code,b.status,b.total_amount,p.payment_type,p.amount
FROM dbo.Bookings b JOIN dbo.Payments p ON p.booking_id=b.booking_id
WHERE b.booking_id>3003 ORDER BY b.booking_id,p.payment_id;
SELECT booking_id,action FROM dbo.AccessLogs WHERE booking_id>=3004 OR booking_id=2004;

SELECT locker_id,amount,state,paid_amount,booking_id,active FROM dbo.BankPayments ORDER BY order_code;
SELECT booking_id,payment_type,amount FROM dbo.Payments WHERE booking_id=1;
SELECT booking_id,status,DATEDIFF(second,end_time,closed_at) AS late_seconds FROM dbo.Bookings WHERE booking_id=1;
SELECT b.booking_id, b.locker_id, b.status, b.opened_at, l.action FROM dbo.Bookings b JOIN dbo.AccessLogs l ON b.booking_id=l.booking_id WHERE b.locker_id=115;
IF (SELECT COUNT(*) FROM dbo.Bookings WHERE locker_id=115)<>1 OR (SELECT COUNT(*) FROM dbo.Payments p JOIN dbo.Bookings b ON b.booking_id=p.booking_id WHERE b.locker_id=115)<>1 THROW 50001, 'A-15 count', 1;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE order_code>0 AND purpose='RENTAL' AND state='CLOSED' AND paid_amount=0 AND active=0 AND booking_id IS NULL)<>1 THROW 50002, 'TC37', 1;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE order_code>0 AND purpose='RENTAL' AND state='BOOKED' AND paid_amount=15000 AND booking_id IS NOT NULL)<>1 THROW 50003, 'TC38', 1;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE order_code>0 AND purpose='RENTAL' AND state='REVIEW' AND paid_amount=10000 AND booking_id IS NULL)<>1 THROW 50004, 'TC39', 1;
IF (SELECT COUNT(*) FROM dbo.AccessLogs WHERE action='NO_SHOW' AND booking_id IN (SELECT booking_id FROM dbo.Bookings WHERE locker_id=115))<>1 THROW 50005, 'TC43', 1;
IF (SELECT COUNT(*) FROM dbo.Payments WHERE booking_id=1 AND payment_type='OVERDUE' AND amount=15000)<>1 THROW 50006, 'TC31', 1;

SELECT locker_id,purpose,target_booking_id,amount,state,paid_amount,booking_id FROM dbo.BankPayments
 WHERE target_booking_id IS NOT NULL ORDER BY locker_id,expires_at;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE locker_id=113 AND purpose='EXTENSION' AND state='CLOSED')<>1 THROW 50007, 'TC46', 1;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE locker_id=113 AND purpose='EXTENSION' AND state='BOOKED' AND booking_id=target_booking_id AND paid_amount=10000)<>1 THROW 50008, 'TC47', 1;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE locker_id=113 AND purpose='OVERDUE' AND state='BOOKED' AND booking_id=target_booking_id AND paid_amount=15000)<>1 THROW 50009, 'TC49', 1;
IF (SELECT COUNT(*) FROM dbo.BankPayments WHERE locker_id=114 AND purpose='EXTENSION' AND state='REVIEW' AND paid_amount=9000 AND booking_id IS NULL)<>1 THROW 50010, 'TC50', 1;
IF EXISTS(SELECT 1 FROM dbo.BankPayments WHERE locker_id=116 AND purpose<>'RENTAL') THROW 50011, 'TC51/52', 1;
