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
package org.graylog.plugins.views.search.rest.exceptionmappers;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.glassfish.jersey.spi.ExtendedExceptionMapper;
import org.graylog.plugins.views.search.errors.SearchError;
import org.graylog.plugins.views.search.errors.SearchException;

/**
 * Maps a {@link SearchException} whose error was caused by the request ({@link SearchError#clientError()})
 * to a 400 response.
 * <p>
 * Every other {@link SearchException} is a server-side error: this mapper does not claim it, so it
 * falls through to the generic exception mapper, which logs it and returns a 500.
 */
public class SearchExceptionMapper implements ExtendedExceptionMapper<SearchException> {
    @Override
    public boolean isMappable(SearchException exception) {
        final SearchError error = exception.error();
        return error != null && error.clientError();
    }

    @Override
    public Response toResponse(SearchException exception) {
        return Response.status(Response.Status.BAD_REQUEST)
                .type(MediaType.APPLICATION_JSON_TYPE)
                .entity(new SearchApiError(exception.getMessage(), exception.error()))
                .build();
    }
}
