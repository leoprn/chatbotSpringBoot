package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.application.port.in.CreateConversationCommand;
import com.example.chatbotSpringBoot.conversation.application.port.in.CreateConversationUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.GetConversationUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.ListConversationsUseCase;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageCommand;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageResult;
import com.example.chatbotSpringBoot.conversation.application.port.in.SendMessageUseCase;
import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
@Tag(name = "Conversations", description = "Gestión de conversaciones del chatbot")
public class ConversationController {

    /**
     * Mientras no exista autenticación, el usuario se identifica con este header.
     * En producción el userId debe salir del token/principal, nunca del cliente.
     */
    static final String USER_ID_HEADER = "X-User-Id";

    private final CreateConversationUseCase createConversationUseCase;
    private final SendMessageUseCase sendMessageUseCase;
    private final GetConversationUseCase getConversationUseCase;
    private final ListConversationsUseCase listConversationsUseCase;

    public ConversationController(
            CreateConversationUseCase createConversationUseCase,
            SendMessageUseCase sendMessageUseCase,
            GetConversationUseCase getConversationUseCase,
            ListConversationsUseCase listConversationsUseCase
    ) {
        this.createConversationUseCase = createConversationUseCase;
        this.sendMessageUseCase = sendMessageUseCase;
        this.getConversationUseCase = getConversationUseCase;
        this.listConversationsUseCase = listConversationsUseCase;
    }

    @GetMapping
    @Operation(
            summary = "Listar conversaciones del usuario",
            description = "Devuelve las conversaciones del usuario ordenadas por fecha de última actualización descendente."
    )
    @ApiResponse(responseCode = "200", description = "Listado de conversaciones")
    public ResponseEntity<List<ConversationResponse>> listConversations(
            @Parameter(description = "Identificador del usuario (temporal, hasta integrar autenticación)")
            @RequestHeader(USER_ID_HEADER) UUID userId
    ) {
        List<ConversationResponse> responses = listConversationsUseCase
                .execute(new UserId(userId))
                .stream()
                .map(ConversationResponse::from)
                .toList();
        return ResponseEntity.ok(responses);
    }

    @GetMapping("/{conversationId}")
    @Operation(
            summary = "Obtener una conversación con sus mensajes",
            description = "Devuelve los datos de la conversación junto con todo el historial ordenado de mensajes. "
                    + "Si la conversación pertenece a otro usuario, responde 404."
    )
    @ApiResponse(responseCode = "200", description = "Conversación encontrada")
    @ApiResponse(responseCode = "404", description = "Conversación no encontrada")
    public ResponseEntity<ConversationDetailResponse> getConversation(
            @PathVariable UUID conversationId,
            @Parameter(description = "Identificador del usuario (temporal, hasta integrar autenticación)")
            @RequestHeader(USER_ID_HEADER) UUID userId
    ) {
        Conversation conversation = getConversationUseCase.execute(
                new ConversationId(conversationId),
                new UserId(userId)
        );
        return ResponseEntity.ok(ConversationDetailResponse.from(conversation));
    }

    @PostMapping
    @Operation(
            summary = "Dar de alta una nueva conversación",
            description = "Crea una conversación activa para el usuario. Si el usuario ya tiene una conversación "
                    + "ACTIVE, devuelve esa en lugar de crear otra."
    )
    @ApiResponse(responseCode = "201", description = "Conversación creada exitosamente")
    @ApiResponse(responseCode = "400", description = "Datos inválidos en la solicitud")
    @ApiResponse(responseCode = "409", description = "Conflicto al crear la conversación")
    public ResponseEntity<ConversationResponse> createConversation(
            @Parameter(description = "Identificador del usuario (temporal, hasta integrar autenticación)")
            @RequestHeader(USER_ID_HEADER) UUID userId,
            @Valid @RequestBody(required = false) CreateConversationRequest request
    ) {

        Conversation created = createConversationUseCase.execute(
                new CreateConversationCommand(
                    new UserId(userId), request!= null ? request.title() : null
                )
        );

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId().value())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(ConversationResponse.from(created));
    }

    @PostMapping("/{conversationId}/messages")
    @Operation(
            summary = "Enviar un mensaje en una conversación",
            description = "Guarda el mensaje del usuario, consulta al LLM vía Spring AI con el historial de la "
                    + "conversación y guarda la respuesta. Una conversación CLOSED no admite mensajes."
    )
    @ApiResponse(responseCode = "201", description = "Mensaje procesado y respuesta generada")
    @ApiResponse(responseCode = "400", description = "Datos inválidos")
    @ApiResponse(responseCode = "404", description = "Conversación no encontrada")
    @ApiResponse(responseCode = "409", description = "Conversación cerrada o modificada concurrentemente")
    public ResponseEntity<SendMessageResponse> sendMessage(
            @PathVariable UUID conversationId,
            @Parameter(description = "Identificador del usuario (temporal, hasta integrar autenticación)")
            @RequestHeader(USER_ID_HEADER) UUID userId,
            @Valid @RequestBody SendMessageRequest request
    ) {
        SendMessageResult result = sendMessageUseCase.execute(
                new SendMessageCommand(
                        new ConversationId(conversationId),
                        new UserId(userId),
                        request.content()
                )
        );

        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{messageId}")
                .buildAndExpand(result.assistantMessage().getId().value())
                .toUri();

        return ResponseEntity
                .created(location)
                .body(SendMessageResponse.from(result));
    }
}
