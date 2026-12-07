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
package org.graylog.events.processor.systemnotification;

import freemarker.cache.ConditionalTemplateConfigurationFactory;
import freemarker.cache.PathGlobMatcher;
import freemarker.core.HTMLOutputFormat;
import freemarker.core.TemplateConfiguration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import freemarker.template.TemplateExceptionHandler;
import org.graylog2.configuration.HttpConfiguration;
import org.graylog2.notifications.Notification;
import org.graylog2.notifications.NotificationService;
import org.graylog2.rest.URIHelper;

import jakarta.inject.Inject;

import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;

import java.io.IOException;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.graylog2.shared.utilities.StringUtils.f;

public class SystemNotificationRenderService {
    public enum Format {HTML, PLAINTEXT}

    private static final String KEY_NODE_ID = "node_id";
    private static final String KEY_TITLE = "_title";
    private static final String KEY_DESCRIPTION = "_description";
    private static final String KEY_CLOUD = "_cloud";

    /**
     * Template key for the {@link URIHelper} used to resolve links in the rendered template against the
     * externally visible base URI. Links the browser will follow should stay relative and only take the
     * external path prefix into account, e.g. {@code ${uri_helper.relativePath('some/path')}}. Use
     * {@code ${uri_helper.resolve('some/path')}} only where an absolute URI is required.
     */
    private static final String KEY_URI_HELPER = "uri_helper";
    public static final String TEMPLATE_BASE_PATH = "/org/graylog2/freemarker/templates/";
    private NotificationService notificationService;
    private org.graylog2.Configuration graylogConfig;
    private HttpConfiguration httpConfiguration;
    private static final freemarker.template.Configuration cfg =
            new freemarker.template.Configuration(freemarker.template.Configuration.VERSION_2_3_28);

    @Inject
    public SystemNotificationRenderService(NotificationService notificationService,
                                           org.graylog2.Configuration graylogConfig,
                                           HttpConfiguration httpConfiguration) {
        this.notificationService = notificationService;
        this.graylogConfig = graylogConfig;
        this.httpConfiguration = httpConfiguration;

        cfg.setDefaultEncoding(UTF_8.name());
        cfg.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        cfg.setLogTemplateExceptions(false);
        cfg.setClassForTemplateLoading(SystemNotificationRenderService.class, TEMPLATE_BASE_PATH);

        TemplateConfiguration tcHTML = new TemplateConfiguration();
        tcHTML.setOutputFormat(HTMLOutputFormat.INSTANCE);
        cfg.setTemplateConfigurations(
                new ConditionalTemplateConfigurationFactory(
                        new PathGlobMatcher(Format.HTML.name() + "/**"),
                        tcHTML));
    }

    public RenderResponse render(Notification.Type type, String key, Format format, Map<String, Object> values) {
        Notification notification = notificationService.getByTypeAndKey(type, key)
                .orElseThrow(() -> new NotFoundException(f("Event type <%s/%s> is not currently active", type, key)));
        return render(notification, format, values);
    }

    /**
     * @param uriHelper resolves links in the rendered template against the externally visible base URI,
     *                  e.g. taking the {@code X-Graylog-Server-URL} request header into account when available.
     *                  Overrides the configured default for this render call only.
     */
    public RenderResponse render(Notification.Type type, String key, Format format, Map<String, Object> values,
                                 URIHelper uriHelper) {
        Notification notification = notificationService.getByTypeAndKey(type, key)
                .orElseThrow(() -> new NotFoundException(f("Event type <%s/%s> is not currently active", type, key)));
        return render(notification, format, values, uriHelper);
    }

    public RenderResponse render(Notification notification) {
        return render(notification, Format.PLAINTEXT, (Map<String, Object>) null);
    }

    public RenderResponse render(Notification notification, Format format) {
        return render(notification, format, (Map<String, Object>) null);
    }

    /**
     * @param uriHelper resolves links in the rendered template against the externally visible base URI,
     *                  e.g. taking the {@code X-Graylog-Server-URL} request header into account when available.
     *                  Overrides the configured default for this render call only.
     */
    public RenderResponse render(Notification notification, Format format, URIHelper uriHelper) {
        return render(notification, format, null, uriHelper);
    }

    /**
     * @param uriHelper resolves links in the rendered template against the externally visible base URI,
     *                  e.g. taking the {@code X-Graylog-Server-URL} request header into account when available.
     *                  Overrides the configured default for this render call only.
     */
    public RenderResponse render(Notification notification, Format format, Map<String, Object> values,
                                 URIHelper uriHelper) {
        final Map<String, Object> resolvedValues = (values != null) ? values : new HashMap<>();
        resolvedValues.put(KEY_URI_HELPER, uriHelper);
        return render(notification, format, resolvedValues);
    }

    public RenderResponse render(Notification notification, Format format, Map<String, Object> values) {
        // Add top level data for template expansion into the details map
        if (values == null) {
            values = new HashMap<>();
        }
        if (notification.getDetails() != null) {
            values.putAll(notification.getDetails());
        }
        if (notification.getNodeId() != null) {
            values.put(KEY_NODE_ID, notification.getNodeId());
        }
        values.put(KEY_CLOUD, graylogConfig.isCloud());
        values.putIfAbsent(KEY_URI_HELPER, new URIHelper(httpConfiguration.getHttpExternalUri()));

        final String templateRelPath = format.toString() + "/" + notification.getType().toString().toLowerCase(Locale.ENGLISH) + ".ftl";
        try (StringWriter writer = new StringWriter()) {
            Template template = cfg.getTemplate(templateRelPath);

            values.put(KEY_TITLE, true);
            values.put(KEY_DESCRIPTION, false);
            template.process(values, writer);
            String title = writer.toString();

            writer.getBuffer().setLength(0);
            values.put(KEY_TITLE, false);
            values.put(KEY_DESCRIPTION, true);
            template.process(values, writer);
            String description = writer.toString();

            return new RenderResponse(title, description);
        } catch (TemplateException e) {
            throw new BadRequestException("Unable to render template " + notification.getType().toString() + ": " + e.getMessage());
        } catch (IOException e) {
            throw new BadRequestException("Unable to locate template " + notification.getType().toString() + ": " + e.getMessage());
        }
    }

    public class RenderResponse {
        public String title;
        public String description;

        public RenderResponse(String title, String description) {
            this.title = title;
            this.description = description;
        }
    }
}
