package vn.smartlocker.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class GuideIndexTest {
    private final ObjectMapper mapper = new ObjectMapper();
    private final GuideIndex index = new GuideIndex(mapper);

    GuideIndexTest() throws Exception {}

    @ParameterizedTest
    @CsvSource({
        "quen pin thi lam sao,2.8",
        "Tôi muốn đặt trước,2.4",
        "Cách mở tủ bằng QR,3.3",
        "Thuê nhanh không cần tài khoản,3.1",
        "Cách gia hạn tại tủ,3.4",
        "Trả tủ trễ có mất phí không,3.5",
        "Tôi đã bị trừ tiền nhưng chưa nhận mã,2.6",
        "Tủ của tôi còn bao nhiêu phút,2.7",
        "Cách hủy đặt trước,2.9",
        "Khách trước chưa trả tủ,README.md",
        "Bật nhắc giờ trả tủ ở đâu,README.md",
        "cach bao su co,README.md"
    })
    void retrievesGuideSection(String question, String section) {
        assertEquals(section, index.search(question, false).orElseThrow().section());
    }

    @Test void adminOnly() {
        assertTrue(index.search("Cách xem doanh thu?", false).isEmpty());
        assertEquals("4.1", index.search("Cách xem doanh thu?", true).orElseThrow().section());
    }

    @Test void refusesUnrelatedOrPrivateInput() {
        var chat = new ChatService(index, mapper, "");
        assertEquals("unknown", chat.ask("Thời tiết ngày mai?", false).mode());
        assertEquals("private", chat.ask("Mã OTP 123456", false).mode());
    }

    @Test void stillWorksWithoutModel() {
        var answer = new ChatService(index, mapper, "").ask("Quên PIN", false);
        assertEquals("guide", answer.mode());
        assertTrue(answer.answer().contains("Lấy OTP"));
        assertTrue(answer.source().contains("2.8"));
    }
}
