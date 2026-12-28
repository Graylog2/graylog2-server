/*
 * Copyright (C) 2020 Graylog, Inc.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the Server Side Public License, version 1,
 * as published by MongoDB, Inc.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * Server Side Public License for more details.
 *
 * You should have received a copy of the Server Side Public License
 * along with this program. If not, see
 * <http://www.mongodb.com/licensing/server-side-public-license>.
 */
package org.graylog2.inputs.transports.netty;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.handler.timeout.ReadTimeoutException;
import org.graylog2.plugin.inputs.MessageInput;
import org.slf4j.Logger;

import java.io.IOException;

public class ExceptionLoggingChannelHandler extends ChannelInboundHandlerAdapter {
    private final MessageInput input;
    private final Logger logger;

    public ExceptionLoggingChannelHandler(MessageInput input, Logger logger) {
        this.input = input;
        this.logger = logger;
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        if (isConnectionReset(cause)) {
            // Peers such as load balancers routinely close connections with a TCP RST. This is harmless.
            if (logger.isTraceEnabled()) {
                logger.trace("{} in Input {} (channel {})",
                        cause.getMessage(),
                        input.toIdentifier(),
                        ctx.channel());
            }
        } else if (cause instanceof ReadTimeoutException) {
            // A read timeout is raised when the io.netty.handler.timeout.ReadTimeoutHandler closes an idle connection.
            // This is desired behavior.
            if (logger.isTraceEnabled()) {
                logger.trace("Read timeout in input {} (channel {})",
                        input.toIdentifier(),
                        ctx.channel());
            }
        } else {
            logger.error("Error in Input {} (channel {}) (cause {})",
                    input.toIdentifier(),
                    ctx.channel(),
                    cause);
        }

        ctx.close();
    }

    // epoll reports "recvAddress(..) failed with error(-104): Connection reset by peer", NIO on Java 21 "Connection reset".
    private static boolean isConnectionReset(Throwable cause) {
        return cause instanceof IOException
                && cause.getMessage() != null
                && cause.getMessage().contains("Connection reset");
    }
}
