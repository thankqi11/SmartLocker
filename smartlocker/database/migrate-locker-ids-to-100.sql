-- Run once against an existing SmartLocker database. New installations already use IDENTITY(100,1).
SET NOCOUNT ON;
SET XACT_ABORT ON;
-- Required by SQL Server when changing tables with filtered indexes.
SET ANSI_NULLS, ANSI_PADDING, ANSI_WARNINGS, ARITHABORT, CONCAT_NULL_YIELDS_NULL, QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;

BEGIN TRY
    BEGIN TRANSACTION;

    SELECT locker_id AS old_id, area_id, locker_code
    INTO #old_lockers
    FROM dbo.Lockers WITH (TABLOCKX, HOLDLOCK);

    IF IDENT_SEED('dbo.Lockers') = 100 AND IDENT_INCR('dbo.Lockers') = 1
    BEGIN
        COMMIT;
        RETURN;
    END;

    -- Keep the original locker for each child row, including archived lockers and closed orders.
    SELECT booking_id, locker_id AS old_id INTO #booking_lockers FROM dbo.Bookings WITH (TABLOCKX, HOLDLOCK);
    SELECT order_code, locker_id AS old_id INTO #payment_lockers FROM dbo.BankPayments WITH (TABLOCKX, HOLDLOCK);

    DECLARE @bookingFk sysname = (SELECT name FROM sys.foreign_keys
        WHERE parent_object_id = OBJECT_ID('dbo.Bookings') AND referenced_object_id = OBJECT_ID('dbo.Lockers'));
    DECLARE @paymentFk sysname = (SELECT name FROM sys.foreign_keys
        WHERE parent_object_id = OBJECT_ID('dbo.BankPayments') AND referenced_object_id = OBJECT_ID('dbo.Lockers'));
    DECLARE @pk sysname = (SELECT name FROM sys.key_constraints
        WHERE parent_object_id = OBJECT_ID('dbo.Lockers') AND type = 'PK');
    IF @bookingFk IS NULL OR @paymentFk IS NULL OR @pk IS NULL
        THROW 50001, 'Expected locker constraints were not found.', 1;

    DECLARE @ddl nvarchar(max) =
        N'ALTER TABLE dbo.Bookings DROP CONSTRAINT ' + QUOTENAME(@bookingFk) +
        N'; ALTER TABLE dbo.BankPayments DROP CONSTRAINT ' + QUOTENAME(@paymentFk) +
        N'; ALTER TABLE dbo.Lockers DROP CONSTRAINT ' + QUOTENAME(@pk);
    EXEC sys.sp_executesql @ddl;

    -- SQL Server cannot change the seed of an existing identity column.
    ALTER TABLE dbo.Lockers DROP COLUMN locker_id;
    ALTER TABLE dbo.Lockers ADD locker_id INT IDENTITY(100,1) NOT NULL;
    SET @ddl = N'ALTER TABLE dbo.Lockers ADD CONSTRAINT ' + QUOTENAME(@pk) + N' PRIMARY KEY (locker_id)';
    EXEC sys.sp_executesql @ddl;

    SELECT o.old_id, l.locker_id AS new_id INTO #id_map
    FROM #old_lockers o JOIN dbo.Lockers l ON l.area_id = o.area_id AND l.locker_code = o.locker_code;

    IF (SELECT COUNT(*) FROM #id_map) <> (SELECT COUNT(*) FROM #old_lockers)
        OR EXISTS (SELECT 1 FROM #id_map HAVING MIN(new_id) <> 100 OR MAX(new_id) <> 99 + COUNT_BIG(*))
        THROW 50002, 'The new locker ID range is incomplete.', 1;

    UPDATE b SET locker_id = m.new_id
    FROM dbo.Bookings b JOIN #booking_lockers s ON s.booking_id = b.booking_id
    JOIN #id_map m ON m.old_id = s.old_id;
    IF @@ROWCOUNT <> (SELECT COUNT(*) FROM #booking_lockers)
        THROW 50003, 'Could not map every booking to its original locker.', 1;

    UPDATE p SET locker_id = m.new_id
    FROM dbo.BankPayments p JOIN #payment_lockers s ON s.order_code = p.order_code
    JOIN #id_map m ON m.old_id = s.old_id;
    IF @@ROWCOUNT <> (SELECT COUNT(*) FROM #payment_lockers)
        THROW 50004, 'Could not map every bank payment to its original locker.', 1;

    SET @ddl = N'ALTER TABLE dbo.Bookings WITH CHECK ADD CONSTRAINT ' + QUOTENAME(@bookingFk) +
        N' FOREIGN KEY (locker_id) REFERENCES dbo.Lockers(locker_id);' +
        N'ALTER TABLE dbo.BankPayments WITH CHECK ADD CONSTRAINT ' + QUOTENAME(@paymentFk) +
        N' FOREIGN KEY (locker_id) REFERENCES dbo.Lockers(locker_id);';
    EXEC sys.sp_executesql @ddl;

    COMMIT;
    SELECT old_id, new_id FROM #id_map ORDER BY new_id;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK;
    THROW;
END CATCH;
