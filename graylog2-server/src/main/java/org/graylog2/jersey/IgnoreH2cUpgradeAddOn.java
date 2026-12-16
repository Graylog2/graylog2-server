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
package org.graylog2.jersey;

import org.glassfish.grizzly.filterchain.BaseFilter;
import org.glassfish.grizzly.filterchain.FilterChainBuilder;
import org.glassfish.grizzly.filterchain.FilterChainContext;
import org.glassfish.grizzly.filterchain.FilterChainEvent;
import org.glassfish.grizzly.filterchain.NextAction;
import org.glassfish.grizzly.http.HttpEvents;
import org.glassfish.grizzly.http.HttpHeader;
import org.glassfish.grizzly.http.HttpServerFilter;
import org.glassfish.grizzly.http.server.AddOn;
import org.glassfish.grizzly.http.server.NetworkListener;
import org.glassfish.grizzly.http.util.Header;

import java.util.Iterator;
import java.util.List;

import static com.google.common.base.Preconditions.checkState;

/**
 * Workaround for Grizzly #2340 ("Serve an h2c upgrade request no filter accepts as plain HTTP/1.1").
 *
 * <p>When Grizzly receives an HTTP/1.1 request carrying an {@code Upgrade} header, {@code HttpCodecFilter}
 * disables HTTP content framing ({@link HttpHeader#setIgnoreContentModifiers(boolean)}) before firing
 * {@link HttpEvents.IncomingHttpUpgradeEvent}. If no HTTP/2 filter accepts an {@code h2c} or {@code h2}
 * upgrade offer, Grizzly leaves content modifiers disabled and the upgrade state set, causing requests with
 * bodies (such as {@code POST} requests from {@code java.net.http.HttpClient}) to hang until timeout and
 * preventing HTTP/1.1 keep-alive connection reuse.
 *
 * <p>This add-on installs {@link IgnoreH2cUpgradeFilter} immediately after {@link HttpServerFilter} to
 * clear Grizzly's upgrade state and re-enable HTTP/1.1 body framing only when the entire {@code Upgrade}
 * offer is {@code h2c} or {@code h2}. Request headers are not rewritten, and mixed or other upgrade offers
 * (such as WebSocket) are left untouched.
 */
public class IgnoreH2cUpgradeAddOn implements AddOn {
    @Override
    public void setup(NetworkListener listener, FilterChainBuilder builder) {
        final int httpServerFilterIndex = builder.indexOfType(HttpServerFilter.class);
        checkState(httpServerFilterIndex >= 0, "HttpServerFilter not found in filter chain");
        builder.add(httpServerFilterIndex + 1, new IgnoreH2cUpgradeFilter());
    }

    static final class IgnoreH2cUpgradeFilter extends BaseFilter {
        private static final String PROTOCOL_H2C = "h2c";
        private static final String PROTOCOL_H2 = "h2";
        private static final String UPGRADE_TOKEN_DELIMITER = ",";

        @Override
        public NextAction handleEvent(FilterChainContext ctx, FilterChainEvent event) {
            if (event instanceof HttpEvents.IncomingHttpUpgradeEvent upgrade) {
                final HttpHeader request = upgrade.getHttpHeader();
                if (isIgnoredUpgradeOffer(request)) {
                    // Grizzly disabled HTTP body framing before firing this event.
                    request.setIgnoreContentModifiers(false);
                    request.getUpgradeDC().recycle();
                    return ctx.getStopAction();
                }
            }
            return ctx.getInvokeAction();
        }

        private static boolean isIgnoredUpgradeOffer(HttpHeader request) {
            final Iterator<String> headerValues = request.getHeaders().values(Header.Upgrade).iterator();
            if (headerValues.hasNext()) {
                return areAllIgnoredProtocols(headerValues);
            }
            final String upgrade = request.getUpgrade();
            return upgrade != null && areAllIgnoredProtocols(List.of(upgrade).iterator());
        }

        private static boolean areAllIgnoredProtocols(Iterator<String> values) {
            boolean hasIgnoredProtocol = false;
            while (values.hasNext()) {
                final String value = values.next();
                if (value == null) {
                    continue;
                }
                for (final String token : value.split(UPGRADE_TOKEN_DELIMITER)) {
                    final String protocol = token.trim();
                    if (protocol.isEmpty()) {
                        continue;
                    }
                    if (isIgnoredProtocol(protocol)) {
                        hasIgnoredProtocol = true;
                    } else {
                        return false;
                    }
                }
            }
            return hasIgnoredProtocol;
        }

        private static boolean isIgnoredProtocol(String protocol) {
            return PROTOCOL_H2C.equalsIgnoreCase(protocol) || PROTOCOL_H2.equalsIgnoreCase(protocol);
        }
    }
}
