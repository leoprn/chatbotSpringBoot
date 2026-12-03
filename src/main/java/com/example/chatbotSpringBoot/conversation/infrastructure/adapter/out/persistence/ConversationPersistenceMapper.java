package com.example.chatbotSpringBoot.conversation.infrastructure.adapter.out.persistence;

import com.example.chatbotSpringBoot.conversation.domain.model.Conversation;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationId;
import com.example.chatbotSpringBoot.conversation.domain.model.ConversationTitle;
import com.example.chatbotSpringBoot.conversation.domain.model.Message;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageId;
import com.example.chatbotSpringBoot.conversation.domain.model.MessageKind;
import com.example.chatbotSpringBoot.conversation.domain.model.UserId;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
class ConversationPersistenceMapper {

    ConversationJpaEntity toJpaEntity(Conversation domain) {
        ConversationJpaEntity entity = new ConversationJpaEntity(
                domain.getId().value(),
                domain.getUserId().value(),
                domain.getTitle().value(),
                domain.getStatus(),
                domain.getCreatedAt(),
                domain.getUpdatedAt(),
                domain.getLastUserMessageAt(),
                domain.getNudgeSentAt(),
                domain.getClosedAt()
        );
        for (Message message : domain.getMessages()) {
            entity.addMessage(new MessageJpaEntity(
                    message.getId().value(),
                    message.getRole(),
                    message.getKind(),
                    message.getContent(),
                    message.getCreatedAt()
            ));
        }
        return entity;
    }

    Conversation toDomain(ConversationJpaEntity entity) {
        List<Message> messages = entity.getMessages().stream()
                .map(msg -> Message.reconstitute(
                        new MessageId(msg.getId()),
                        msg.getRole(),
                        msg.getKind() != null ? msg.getKind() : MessageKind.CHAT,
                        msg.getContent(),
                        msg.getCreatedAt()
                ))
                .toList();

        return Conversation.reconstitute(
                new ConversationId(entity.getId()),
                new UserId(entity.getUserId()),
                ConversationTitle.of(entity.getTitle()),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getLastUserMessageAt(),
                entity.getNudgeSentAt(),
                entity.getClosedAt(),
                messages,
                entity.getVersion()
        );
    }

    /**
     * Reconstitute sin cargar el historial. Se usa en las consultas de candidatas del job:
     * el job solo necesita metadatos para decidir, y el guardado re-lee la entidad completa
     * antes de agregar el mensaje. Evita el producto cartesiano entre conversaciones y mensajes
     * que rompería el LIMIT del lote.
     */
    Conversation toDomainSummary(ConversationJpaEntity entity) {
        return Conversation.reconstitute(
                new ConversationId(entity.getId()),
                new UserId(entity.getUserId()),
                ConversationTitle.of(entity.getTitle()),
                entity.getStatus(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getLastUserMessageAt(),
                entity.getNudgeSentAt(),
                entity.getClosedAt(),
                List.of(),
                entity.getVersion()
        );
    }
}
