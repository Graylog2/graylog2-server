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
package org.graylog.security.certutil.csr;

import org.graylog.security.certutil.CaKeystore;
import org.graylog.security.certutil.cert.CertificateChain;
import org.graylog.security.certutil.csr.exceptions.ClientCertGenerationException;
import org.graylog2.indexer.security.SecurityAdapter;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClientCertGeneratorTest {

    private static final String PRINCIPAL = "alice";

    @Test
    void removesPrincipalFromAddedRolesWhenAddingToARoleFails() throws Exception {
        final CertificateChain certificateChain = mock(CertificateChain.class);
        final CaKeystore caKeystore = mock(CaKeystore.class);
        when(caKeystore.signCertificateRequest(any(), any())).thenReturn(certificateChain);

        final SecurityAdapter securityAdapter = mock(SecurityAdapter.class);
        when(securityAdapter.addUserToRoleMapping("added", PRINCIPAL)).thenReturn(new SecurityAdapter.MappingResponse("OK", "'added' updated."));
        when(securityAdapter.addUserToRoleMapping("existing", PRINCIPAL)).thenReturn(SecurityAdapter.MappingResponse.OK_USER_ALREADY_IN_MAPPING);
        when(securityAdapter.addUserToRoleMapping("failing", PRINCIPAL)).thenThrow(new RuntimeException("mapping failed"));

        final ClientCertGenerator generator = new ClientCertGenerator(caKeystore, securityAdapter);

        assertThatThrownBy(() -> generator.generateClientCert(PRINCIPAL, List.of("added", "existing", "failing"), null, Duration.ofDays(1)))
                .isInstanceOf(ClientCertGenerationException.class)
                .hasMessageContaining("mapping failed");

        verify(securityAdapter).removeUserFromRoleMapping("added", PRINCIPAL);
        // the principal was already mapped before, so it must stay there
        verify(securityAdapter, never()).removeUserFromRoleMapping("existing", PRINCIPAL);
        verify(securityAdapter, never()).removeUserFromRoleMapping("failing", PRINCIPAL);
    }
}
