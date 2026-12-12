package by.gendarme.chatservice.controller;

import by.gendarme.chatservice.dto.ConversationDetailResponse;
import by.gendarme.chatservice.dto.ConversationResponse;
import by.gendarme.chatservice.dto.CreateConversationRequest;
import by.gendarme.chatservice.security.CurrentUser;
import by.gendarme.chatservice.security.UserContext;
import by.gendarme.chatservice.service.ConversationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
@Tag(name = "Conversations", description = "Stored chat history")
public class ConversationController {

    private final ConversationService conversationService;

    public ConversationController(ConversationService conversationService) {
        this.conversationService = conversationService;
    }

    @GetMapping
    @Operation(summary = "List conversations")
    public Flux<ConversationResponse> list(@CurrentUser UserContext user) {
        return conversationService.list(user.userId());
    }

    @PostMapping
    @Operation(summary = "Create a conversation")
    public Mono<ResponseEntity<ConversationResponse>> create(@CurrentUser UserContext user,
                                                             @Valid @RequestBody CreateConversationRequest request) {
        return conversationService.create(user.userId(), request)
                .map(response -> ResponseEntity.status(HttpStatus.CREATED).body(response));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a conversation with messages")
    public Mono<ConversationDetailResponse> detail(@CurrentUser UserContext user,
                                                   @PathVariable UUID id) {
        return conversationService.detail(user.userId(), id);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a conversation")
    public Mono<ResponseEntity<Void>> delete(@CurrentUser UserContext user,
                                             @PathVariable UUID id) {
        return conversationService.delete(user.userId(), id)
                .thenReturn(ResponseEntity.noContent().build());
    }
}
