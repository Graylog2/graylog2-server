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
package org.graylog2.web.resources;

import com.floreysoft.jmte.Engine;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.graylog2.Configuration;
import org.graylog2.configuration.ContentStreamConfiguration;
import org.graylog2.configuration.HttpConfiguration;
import org.graylog2.configuration.TelemetryConfiguration;
import org.graylog2.featureflag.FeatureFlags;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.web.customization.Config;
import org.joda.time.DateTimeZone;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AppConfigResourceTest {
    @Test
    void loginAnimationIsEnabledByDefault() {
        assertThat(new Configuration().isLoginAnimationEnabled()).isTrue();
    }

    @Test
    void exposesLoginAnimationSettingWhenDisabled() {
        assertThat(renderConfig(false)).endsWith("""
                  globalInputsOnly: false,
                  loginAnimationEnabled: false
                };
                """);
    }

    @Test
    void omitsLoginAnimationSettingWhenEnabled() {
        assertThat(renderConfig(true)).endsWith("""
                  globalInputsOnly: false,
                };
                """);
    }

    private String renderConfig(boolean loginAnimationEnabled) {
        final Configuration configuration = mock(Configuration.class);
        when(configuration.getRootTimeZone()).thenReturn(DateTimeZone.UTC);
        when(configuration.isLoginAnimationEnabled()).thenReturn(loginAnimationEnabled);
        final HttpConfiguration httpConfiguration = mock(HttpConfiguration.class);
        when(httpConfiguration.getHttpExternalUri()).thenReturn(URI.create("http://localhost:9000/"));
        final HttpHeaders headers = mock(HttpHeaders.class);
        when(headers.getRequestHeaders()).thenReturn(new MultivaluedHashMap<>());

        final AppConfigResource resource = new AppConfigResource(configuration, httpConfiguration, Engine.createEngine(),
                Map.of(), new ObjectMapperProvider().get(), mock(FeatureFlags.class), mock(TelemetryConfiguration.class),
                new ContentStreamConfiguration(), Config.empty());

        return resource.get(headers);
    }
}
