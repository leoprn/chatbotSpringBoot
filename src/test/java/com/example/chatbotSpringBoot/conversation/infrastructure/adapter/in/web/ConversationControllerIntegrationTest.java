package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.in.web;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageRole;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import com.example.chatbotSpringBoot.conversation.domain.port.out.ConversationRepository;
import com.example.chatbotSpringBoot.conversation.domain.port.out.LlmChatPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class ConversationControllerIntegrationTest {

    private static final String USER_ID_HEADER = "X-User-Id";

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private LlmChatPort llmChatPort;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    @Test
    void shouldCreateConversationWithCustomTitleAndPersistIt() throws Exception {
        UUID userId = UUID.randomUUID();

        MvcResult result = mockMvc.perform(post("/api/v1/conversations")
                        .header(USER_ID_HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Mi primera charla con Spring"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.title").value("Mi primera charla con Spring"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        String id = body.get("id").asString();

        Conversation persisted = conversationRepository.findById(ConversationId.from(id)).orElseThrow();
        assertThat(persisted.getUserId()).isEqualTo(new UserId(userId));
    }

    @Test
    void shouldCreateConversationWithDefaultTitleWhenBodyIsOmitted() throws Exception {
        mockMvc.perform(post("/api/v1/conversations")
                        .header(USER_ID_HEADER, UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Nueva conversación"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void shouldReturnExistingActiveConversationWhenCreatingTwice() throws Exception {
        UUID userId = UUID.randomUUID();

        MvcResult first = mockMvc.perform(post("/api/v1/conversations")
                        .header(USER_ID_HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Única"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        MvcResult second = mockMvc.perform(post("/api/v1/conversations")
                        .header(USER_ID_HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title": "Otra"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Única"))
                .andReturn();

        assertThat(objectMapper.readTree(second.getResponse().getContentAsString()).get("id").asString())
                .isEqualTo(objectMapper.readTree(first.getResponse().getContentAsString()).get("id").asString());
    }

    @Test
    void shouldReturn400WhenTitleExceedsMaxLength() throws Exception {
        String tooLongTitle = "x".repeat(ConversationTitle.MAX_LENGTH + 1);

        mockMvc.perform(post("/api/v1/conversations")
                        .header(USER_ID_HEADER, UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "%s"
                                }
                                """.formatted(tooLongTitle)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void shouldReturn400WhenUserHeaderIsMissing() throws Exception {
        mockMvc.perform(post("/api/v1/conversations"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Header requerido"));
    }

    @Test
    void shouldSendMessagePersistBothMessagesAndReturnLlmReply() throws Exception {
        UUID userId = UUID.randomUUID();
        Conversation conversation = persistConversation(userId, "Chat con Gemma");
        when(llmChatPort.generateReply(anyList())).thenReturn("Respuesta simulada de LM Studio");

        mockMvc.perform(post("/api/v1/conversations/{id}/messages", conversation.getId().value())
                        .header(USER_ID_HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Hola Gemma"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.conversationId").value(conversation.getId().value().toString()))
                .andExpect(jsonPath("$.userMessage.role").value("USER"))
                .andExpect(jsonPath("$.userMessage.kind").value("CHAT"))
                .andExpect(jsonPath("$.userMessage.content").value("Hola Gemma"))
                .andExpect(jsonPath("$.assistantMessage.role").value("ASSISTANT"))
                .andExpect(jsonPath("$.assistantMessage.content").value("Respuesta simulada de LM Studio"));

        Conversation updated = conversationRepository.findById(conversation.getId()).orElseThrow();
        assertThat(updated.getMessages()).hasSize(2);
        assertThat(updated.getMessages().get(0).getRole()).isEqualTo(MessageRole.USER);
        assertThat(updated.getMessages().get(1).getRole()).isEqualTo(MessageRole.ASSISTANT);
        assertThat(updated.getLastUserMessageAt()).isNotNull();
    }

    @Test
    void shouldReturn404WhenSendingMessageToUnknownConversation() throws Exception {
        mockMvc.perform(post("/api/v1/conversations/{id}/messages", UUID.randomUUID())
                        .header(USER_ID_HEADER, UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Hola"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Conversación no encontrada"));
    }

    @Test
    void shouldReturn404WhenSendingMessageToAnotherUsersConversation() throws Exception {
        Conversation conversation = persistConversation(UUID.randomUUID(), "Privada");

        mockMvc.perform(post("/api/v1/conversations/{id}/messages", conversation.getId().value())
                        .header(USER_ID_HEADER, UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Hola"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Conversación no encontrada"));
    }

    @Test
    void shouldReturn409WhenSendingMessageToClosedConversation() throws Exception {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        Conversation conversation = Conversation.start(
                new UserId(userId),
                ConversationTitle.of("Cerrada"),
                now
        );
        conversation.addUserMessage("Hola", now);
        conversation.close(now, "Hasta pronto");
        conversationRepository.save(conversation);

        mockMvc.perform(post("/api/v1/conversations/{id}/messages", conversation.getId().value())
                        .header(USER_ID_HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "Hola de nuevo"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conversación cerrada"));
    }

    @Test
    void shouldReturn400WhenMessageContentIsBlank() throws Exception {
        UUID userId = UUID.randomUUID();
        Conversation conversation = persistConversation(userId, "Chat");

        mockMvc.perform(post("/api/v1/conversations/{id}/messages", conversation.getId().value())
                        .header(USER_ID_HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "content": "   "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Error de validación"));
    }

    @Test
    void shouldGetConversationWithOrderedMessages() throws Exception {
        UUID userId = UUID.randomUUID();
        Instant now = Instant.now();
        Conversation conversation = Conversation.start(
                new UserId(userId),
                ConversationTitle.of("Historial completo"),
                now
        );
        conversation.addUserMessage("Primer mensaje", now);
        conversation.addAssistantMessage("Primera respuesta", now);
        conversationRepository.save(conversation);

        mockMvc.perform(get("/api/v1/conversations/{id}", conversation.getId().value())
                        .header(USER_ID_HEADER, userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(conversation.getId().value().toString()))
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.title").value("Historial completo"))
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[0].role").value("USER"))
                .andExpect(jsonPath("$.messages[0].kind").value("CHAT"))
                .andExpect(jsonPath("$.messages[0].content").value("Primer mensaje"))
                .andExpect(jsonPath("$.messages[1].role").value("ASSISTANT"))
                .andExpect(jsonPath("$.messages[1].content").value("Primera respuesta"));
    }

    @Test
    void shouldReturn404WhenGettingUnknownConversation() throws Exception {
        mockMvc.perform(get("/api/v1/conversations/{id}", UUID.randomUUID())
                        .header(USER_ID_HEADER, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Conversación no encontrada"));
    }

    @Test
    void shouldReturn404WhenGettingAnotherUsersConversation() throws Exception {
        Conversation conversation = persistConversation(UUID.randomUUID(), "Privada");

        mockMvc.perform(get("/api/v1/conversations/{id}", conversation.getId().value())
                        .header(USER_ID_HEADER, UUID.randomUUID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Conversación no encontrada"));
    }

    @Test
    void shouldListOnlyConversationsOwnedByUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        Conversation mine = persistConversation(userId, "Mía");
        Conversation other = persistConversation(otherUserId, "Ajena");

        MvcResult result = mockMvc.perform(get("/api/v1/conversations")
                        .header(USER_ID_HEADER, userId))
                .andExpect(status().isOk())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).contains(mine.getId().value().toString());
        assertThat(body).doesNotContain(other.getId().value().toString());
    }

    private Conversation persistConversation(UUID userId, String title) {
        Instant now = Instant.now();
        Conversation conversation = Conversation.start(
                new UserId(userId),
                ConversationTitle.of(title),
                now
        );
        return conversationRepository.save(conversation);
    }
}
