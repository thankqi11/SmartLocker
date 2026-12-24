SET NOCOUNT ON; SET XACT_ABORT ON; BEGIN TRANSACTION; IF (SELECT COUNT(*) FROM dbo.Users)<>1 OR EXISTS(SELECT 1 FROM dbo.Areas) THROW 50000, 'Requires an empty isolated copy', 1;
SET IDENTITY_INSERT dbo.Users ON;
INSERT dbo.Users(user_id,email,full_name,password_hash,user_role) SELECT 2,'2@smartlocker.local',N'Khách hàng 2',password_hash,'CUSTOMER' FROM dbo.Users WHERE user_id=1;
SET IDENTITY_INSERT dbo.Users OFF;
DBCC CHECKIDENT ('dbo.Users', RESEED, 1002) WITH NO_INFOMSGS;
COMMIT;
