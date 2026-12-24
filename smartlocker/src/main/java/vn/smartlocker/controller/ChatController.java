package vn.smartlocker.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import vn.smartlocker.config.SecurityConfig.Viewer;
import vn.smartlocker.service.ChatService;

@RestController
public class ChatController {
    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @PostMapping("/chat/ask")
    public ResponseEntity<ChatService.Reply> ask(@RequestParam String question,
                                                @AuthenticationPrincipal Viewer viewer) {
        if (question.isBlank() || question.length() > 400)
            return ResponseEntity.badRequest().build();
        var reply = chat.ask(question.strip(), viewer != null && viewer.admin());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(reply);
    }
}
