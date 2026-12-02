package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.utils.tlutils.TlUtils;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.Collections;
import java.util.HashMap;

public class ForwardRetryRequestTest {
    @Test
    public void retryUsesOneSourceIdEvenWhenBothStoredFieldsArePresent() {
        TLRPC.TL_message outgoing = new TLRPC.TL_message();
        outgoing.id = -5;
        outgoing.fwd_msg_id = 567;
        outgoing.random_id = 891L;
        TLRPC.TL_messages_forwardMessages request = new TLRPC.TL_messages_forwardMessages();
        assertTrue(TlUtils.setForwardRetrySource(request, outgoing, 567));
        assertEquals(Collections.singletonList(567), request.id);
        assertEquals(Collections.singletonList(891L), request.random_id);

        TLRPC.TL_messages_forwardMessages fallback = new TLRPC.TL_messages_forwardMessages();
        assertTrue(TlUtils.setForwardRetrySource(fallback, outgoing, 0));
        assertEquals(request.id, fallback.id);
        assertEquals(request.random_id, fallback.random_id);
    }

    @Test
    public void retryWithoutAValidSourceDoesNotStageAnUnpairedRandomId() {
        TLRPC.TL_message outgoing = new TLRPC.TL_message();
        outgoing.id = -5;
        outgoing.random_id = 891L;
        TLRPC.TL_messages_forwardMessages request = new TLRPC.TL_messages_forwardMessages();
        assertFalse(TlUtils.setForwardRetrySource(request, outgoing, 0));
        assertTrue(request.id.isEmpty());
        assertTrue(request.random_id.isEmpty());
    }

    @Test
    public void onlyAnExplicitlyRetainedDestinationAddressesTheRetry() {
        long botId = 42;
        int topicId = 123;
        TLRPC.TL_message outgoing = new TLRPC.TL_message();
        outgoing.id = -5;
        outgoing.fwd_msg_id = 567;
        outgoing.random_id = 891L;
        outgoing.params = new HashMap<>();
        outgoing.params.put("fwd_id", "567");
        outgoing.reply_to = BotForumHelper.resolveTopicReply(SendMessageChatArguments.forBotForumTopic(botId, topicId + 1), botId);
        assertEquals(0, BotForumHelper.readForwardTopic(outgoing));
        BotForumHelper.retainForwardTopic(outgoing, topicId);

        TLRPC.TL_message reloaded = new TLRPC.TL_message();
        reloaded.id = outgoing.id;
        reloaded.fwd_msg_id = outgoing.fwd_msg_id;
        reloaded.random_id = outgoing.random_id;
        reloaded.params = new HashMap<>(outgoing.params);
        TLRPC.TL_messages_forwardMessages request = new TLRPC.TL_messages_forwardMessages();
        request.from_peer = new TLRPC.TL_inputPeerEmpty();
        TLRPC.TL_inputPeerUser bot = new TLRPC.TL_inputPeerUser();
        bot.user_id = botId;
        request.to_peer = bot;
        BotForumHelper.applyForwardTopic(request, BotForumHelper.readForwardTopic(reloaded));
        assertTrue(TlUtils.setForwardRetrySource(request, reloaded, Integer.parseInt(reloaded.params.get("fwd_id"))));

        SerializedData serialized = new SerializedData();
        request.serializeToStream(serialized);
        SerializedData data = new SerializedData(serialized.toByteArray());
        assertEquals(TLRPC.TL_messages_forwardMessages.constructor, data.readInt32(true));
        assertTrue((data.readInt32(true) & TLObject.FLAG_9) != 0);
        assertEquals(TLRPC.TL_inputPeerEmpty.constructor, data.readInt32(true));
        data.readInt32(true); // Vector constructor for id.
        assertEquals(1, data.readInt32(true));
        assertEquals(567, data.readInt32(true));
        data.readInt32(true); // Vector constructor for random_id.
        assertEquals(1, data.readInt32(true));
        assertEquals(891L, data.readInt64(true));
        assertEquals(botId, TLRPC.InputPeer.TLdeserialize(data, data.readInt32(true), true).user_id);
        assertEquals(topicId, data.readInt32(true));
    }
}
