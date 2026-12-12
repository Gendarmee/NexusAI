package by.gendarme.chatservice.service;

import by.gendarme.chatservice.dto.ChatMessageDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class TokenEstimator {

    public long estimateMessages(List<ChatMessageDto> messages) {
        long total = 2;
        for (ChatMessageDto message : messages) {
            total += 4;
            total += estimateText(contentToText(message.content()));
        }
        return Math.max(1, total);
    }

    public long estimateText(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int chars = text.codePointCount(0, text.length());
        long nonAscii = text.codePoints().filter(codePoint -> codePoint > 127).count();
        double divisor = nonAscii * 2 > chars ? 2.5 : 4.0;
        return Math.max(1, (long) Math.ceil(chars / divisor));
    }

    public String contentToText(Object content) {
        if (content == null) {
            return "";
        }
        if (content instanceof String text) {
            return text;
        }
        if (content instanceof List<?> parts) {
            StringBuilder builder = new StringBuilder();
            for (Object part : parts) {
                builder.append(contentToText(part)).append(' ');
            }
            return builder.toString().trim();
        }
        if (content instanceof Map<?, ?> map) {
            Object text = map.get("text");
            if (text != null) {
                return String.valueOf(text);
            }
            Object nested = map.get("content");
            if (nested != null) {
                return contentToText(nested);
            }
            return "";
        }
        return String.valueOf(content);
    }
}
