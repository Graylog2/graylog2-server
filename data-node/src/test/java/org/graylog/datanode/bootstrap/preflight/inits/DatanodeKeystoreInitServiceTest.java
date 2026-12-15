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
package org.graylog.datanode.bootstrap.preflight.inits;

import com.google.common.eventbus.EventBus;
import org.graylog.datanode.DatanodeTestUtils;
import org.graylog.datanode.bootstrap.preflight.DatanodeCertReceiver;
import org.graylog.datanode.configuration.DatanodeKeystore;
import org.graylog.datanode.opensearch.CsrRequester;
import org.graylog2.bootstrap.preflight.PasswordSecretPreflightCheck;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatanodeKeystoreInitServiceTest {

    private final CsrRequester csrRequester = mock(CsrRequester.class);
    private final PasswordSecretPreflightCheck passwordSecretCheck = mock(PasswordSecretPreflightCheck.class);

    @Test
    void createsNewKeyAndRequestsCertificateAfterPasswordSecretChange(@TempDir Path tempDir) throws Exception {
        keystore(tempDir, "old-secret").initWithSelfSignedCertificate();
        when(passwordSecretCheck.storedSecretMatches()).thenReturn(true);

        final DatanodeKeystore keystore = keystore(tempDir, "new-secret");
        initService(keystore).runInit();

        keystore.upgradeIfNeeded(); // opens with the new secret
        verify(csrRequester).triggerCertificateSigningRequest();
    }

    @Test
    void keepsKeystoreIfPasswordSecretDoesNotMatchCluster(@TempDir Path tempDir) throws Exception {
        keystore(tempDir, "old-secret").initWithSelfSignedCertificate();
        when(passwordSecretCheck.storedSecretMatches()).thenReturn(false);

        assertThatThrownBy(() -> initService(keystore(tempDir, "mistyped-secret")).runInit())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("password_secret");

        keystore(tempDir, "old-secret").upgradeIfNeeded(); // still opens with the old secret
        verify(csrRequester, never()).triggerCertificateSigningRequest();
    }

    private DatanodeKeystoreInitService initService(DatanodeKeystore keystore) {
        return new DatanodeKeystoreInitService(keystore, csrRequester, mock(DatanodeCertReceiver.class),
                mock(ClusterConfigService.class), passwordSecretCheck);
    }

    private static DatanodeKeystore keystore(Path tempDir, String passwordSecret) {
        return new DatanodeKeystore(DatanodeTestUtils.tempDirectories(tempDir), passwordSecret, new EventBus());
    }
}
