package org.telegram.messenger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.utils.tlutils.TlUtils;
import org.telegram.tgnet.TLRPC;

import java.util.Collections;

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
}
