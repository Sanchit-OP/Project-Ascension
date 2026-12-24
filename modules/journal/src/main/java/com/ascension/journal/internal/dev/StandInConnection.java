package com.ascension.journal.internal.dev;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.AbstractSet;
import java.util.Collections;
import java.util.Iterator;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.ChannelAttributes;
import org.jetbrains.annotations.Nullable;

/** A connection with nobody on the other end, for {@link JournalChecks}' stand-in players: it takes every packet and answers none. */
final class StandInConnection extends Connection {

    /** Contains every channel and lists none: "this connection can carry anything". */
    private static final class EveryChannel extends AbstractSet<ResourceLocation> {
        @Override
        public boolean contains(Object o) {
            return true;
        }

        @Override
        public Iterator<ResourceLocation> iterator() {
            return Collections.emptyIterator();
        }

        @Override
        public int size() {
            return 0;
        }
    }

    StandInConnection() {
        super(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(this);
        this.channel().attr(ChannelAttributes.ADHOC_CHANNELS).set(new EveryChannel());
    }

    @Override
    public void send(Packet<?> packet, @Nullable PacketSendListener listener, boolean flush) {
    }

    @Override
    public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> protocolInfo, T packetListener) {
    }

    @Override
    public void setupOutboundProtocol(ProtocolInfo<?> protocolInfo) {
    }

    @Override
    public void tick() {
    }
}
