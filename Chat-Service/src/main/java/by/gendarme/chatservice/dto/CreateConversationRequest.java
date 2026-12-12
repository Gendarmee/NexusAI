package by.gendarme.chatservice.dto;

import jakarta.validation.constraints.Size;

public record CreateConversationRequest(
        @Size(max = 200) String title,
        @Size(max = 200) String model
) {
}
