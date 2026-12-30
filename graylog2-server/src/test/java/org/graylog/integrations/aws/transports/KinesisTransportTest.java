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
package org.graylog.integrations.aws.transports;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.eventbus.EventBus;
import org.graylog.integrations.aws.AWSClientBuilderUtil;
import org.graylog.integrations.aws.AWSMessageType;
import org.graylog.integrations.aws.codecs.AWSCodec;
import org.graylog.integrations.aws.inputs.AWSInput;
import org.graylog2.plugin.InputFailureRecorder;
import org.graylog2.plugin.LocalMetricRegistry;
import org.graylog2.plugin.configuration.Configuration;
import org.graylog2.plugin.configuration.ConfigurationRequest;
import org.graylog2.plugin.configuration.fields.BooleanField;
import org.graylog2.plugin.configuration.fields.ConfigurationField;
import org.graylog2.plugin.inputs.MessageInput;
import org.graylog2.plugin.inputs.MisfireException;
import org.graylog2.plugin.system.NodeId;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.Mockito.mock;

public class KinesisTransportTest {

    @Test
    public void testValidateEndpoint() throws MisfireException {

        // Validate that no exception occurs for valid URI.
        KinesisTransport.validateEndpoint("https://graylog.org", "Graylog");

        // Validate that no exception occurs for blank and null URL.
        KinesisTransport.validateEndpoint("", "Blank");
        KinesisTransport.validateEndpoint(null, "Null");

        // Verify exception occurs for invalid URI.
        assertThatThrownBy(() -> KinesisTransport.validateEndpoint("haha not a url", "Bad URI"))
                .isExactlyInstanceOf(MisfireException.class)
                .hasMessageContaining("Override Endpoint")
                .hasMessageContaining("is invalid");

        assertThatThrownBy(() -> KinesisTransport.validateEndpoint("unknown-scheme://graylog.org", "Graylog"))
                .isExactlyInstanceOf(MisfireException.class)
                .hasMessageContaining("Override Endpoint")
                .hasMessageContaining("is invalid");
    }

    @Test
    public void testLaunchRejectsInvalidKinesisEndpoint() {
        final Configuration configuration = new Configuration(Map.of(
                AWSInput.CK_AWS_REGION, "us-east-1",
                AWSInput.CK_IAM_ENDPOINT, "https://iam.amazonaws.com",
                AWSInput.CK_KINESIS_ENDPOINT, "not a url",
                AWSCodec.CK_AWS_MESSAGE_TYPE, AWSMessageType.KINESIS_RAW.name()
        ));
        final KinesisTransport transport = new KinesisTransport(configuration, new EventBus(), mock(NodeId.class),
                mock(LocalMetricRegistry.class), new ObjectMapper(), mock(AWSClientBuilderUtil.class));

        assertThatThrownBy(() -> transport.launch(mock(MessageInput.class), mock(InputFailureRecorder.class)))
                .isExactlyInstanceOf(MisfireException.class)
                .hasMessage("The specified [Kinesis] Override Endpoint [not a url] is invalid.");
    }

    @Test
    public void testConfigContainsSingleTableStateTrackingField() {
        final ConfigurationRequest request = new KinesisTransport.Config().getRequestedConfiguration();

        assertThat(request.containsField(KinesisTransport.CK_KINESIS_SINGLE_TABLE_STATE_TRACKING)).isTrue();

        final ConfigurationField field = request.getField(KinesisTransport.CK_KINESIS_SINGLE_TABLE_STATE_TRACKING);
        assertThat(field).isInstanceOf(BooleanField.class);
        // The field defaults to false so editing an existing input does not trigger the migration.
        assertThat(field.getDefaultValue()).isEqualTo(false);
    }
}
