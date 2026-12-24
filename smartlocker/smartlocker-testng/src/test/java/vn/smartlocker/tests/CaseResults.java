package vn.smartlocker.tests;

import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import org.testng.ITestListener;
import org.testng.ITestResult;

/** Ghi kết quả TestNG sau khi kiểm tra, không suy ra kết quả từ số ảnh hay nhật ký SQL. */
public final class CaseResults implements ITestListener {
    @Override public void onTestSuccess(ITestResult result) { record(result, "PASS"); }
    @Override public void onTestFailure(ITestResult result) { record(result, "FAIL"); }
    @Override public void onTestSkipped(ITestResult result) { record(result, "SKIP"); }

    private void record(ITestResult result, String status) {
        String line = result.getMethod().getMethodName() + "\t" + status + "\t"
                + (result.getEndMillis() - result.getStartMillis()) + "\t" + result.getMethod().getDescription();
        System.out.println(line);
        if (result.getThrowable() != null) System.err.println(result.getThrowable());
        try {
            var path = ((SmartLockerTest) result.getInstance()).env.evidence.resolve("results.tsv");
            if (Files.notExists(path)) Files.writeString(path, "Phương thức\tKết quả\tThời gian (ms)\tMục tiêu\n");
            Files.writeString(path, line + "\n", StandardOpenOption.APPEND);
        } catch (Exception ex) {
            System.err.println("Không thể lưu results.tsv: " + ex.getMessage());
        }
    }
}
