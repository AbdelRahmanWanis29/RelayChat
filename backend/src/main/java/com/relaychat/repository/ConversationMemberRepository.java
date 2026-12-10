package com.relaychat.repository;

import com.relaychat.entity.ConversationMember;
import java.util.List;
import org.springframework.data.jpa.repository.*;

public interface ConversationMemberRepository extends JpaRepository<ConversationMember, Long> {
    boolean existsByConversationIdAndUserId(long conversationId, long userId);

    @Query("select m.conversation.id from ConversationMember m where m.user.id = :userId order by m.conversation.id desc")
    List<Long> conversationIds(long userId);

    @Query("select m from ConversationMember m join fetch m.user where m.conversation.id = :conversationId order by m.user.id")
    List<ConversationMember> participants(long conversationId);
}
