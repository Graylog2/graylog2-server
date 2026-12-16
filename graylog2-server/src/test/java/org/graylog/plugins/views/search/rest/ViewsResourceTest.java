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
package org.graylog.plugins.views.search.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotFoundException;
import org.apache.shiro.authz.Permission;
import org.apache.shiro.subject.Subject;
import org.assertj.core.api.Assertions;
import org.graylog.plugins.views.search.Query;
import org.graylog.plugins.views.search.Search;
import org.graylog.plugins.views.search.SearchDomain;
import org.graylog.plugins.views.search.permissions.SearchUser;
import org.graylog.plugins.views.search.searchfilters.ReferencedSearchFiltersHelper;
import org.graylog.plugins.views.search.searchfilters.db.SearchFilterVisibilityCheckStatus;
import org.graylog.plugins.views.search.searchfilters.db.SearchFilterVisibilityChecker;
import org.graylog.plugins.views.search.searchfilters.model.InlineQueryStringSearchFilter;
import org.graylog.plugins.views.search.searchfilters.model.ReferencedQueryStringSearchFilter;
import org.graylog.plugins.views.search.searchfilters.model.UsedSearchFilter;
import org.graylog.plugins.views.search.searchfilters.model.UsesSearchFilters;
import org.graylog.plugins.views.search.searchtypes.MessageList;
import org.graylog.plugins.views.search.views.Position;
import org.graylog.plugins.views.search.views.UnknownWidgetConfigDTO;
import org.graylog.plugins.views.search.views.ViewDTO;
import org.graylog.plugins.views.search.views.ViewResolver;
import org.graylog.plugins.views.search.views.ViewResolverDecoder;
import org.graylog.plugins.views.search.views.ViewService;
import org.graylog.plugins.views.search.views.ViewStateDTO;
import org.graylog.plugins.views.search.views.WidgetDTO;
import org.graylog.plugins.views.search.views.WidgetPositionDTO;
import org.graylog.plugins.views.startpage.StartPageService;
import org.graylog.plugins.views.startpage.recentActivities.RecentActivityService;
import org.graylog.security.UserContext;
import org.graylog.security.shares.CreateEntityRequest;
import org.graylog.security.shares.EntityShareRequest;
import org.graylog.security.shares.EntitySharesService;
import org.graylog2.audit.AuditEventSender;
import org.graylog2.dashboards.events.DashboardDeletedEvent;
import org.graylog2.database.entities.DefaultEntityScope;
import org.graylog2.database.entities.source.EntitySourceService;
import org.graylog2.events.ClusterEventBus;
import org.graylog2.plugin.cluster.ClusterConfigService;
import org.graylog2.plugin.database.ValidationException;
import org.graylog2.plugin.database.users.User;
import org.graylog2.security.PasswordAlgorithmFactory;
import org.graylog2.shared.bindings.providers.ObjectMapperProvider;
import org.graylog2.shared.security.Permissions;
import org.graylog2.users.UserImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ViewsResourceTest {
    private static final String VIEW_ID = "test-view";
    private static final String SEARCH_ID = "6141d457d3a6b9d73c8ac55a";
    private static final Map<String, ViewResolver> EMPTY_VIEW_RESOLVERS = Collections.emptyMap();
    private static final SearchFilterVisibilityChecker EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER = searchFilterVisibilityChecker(Collections.emptyList());

    private static final SearchUser SEARCH_USER = TestSearchUser.builder()
            .withUser(testUser -> testUser.withUsername("testuser"))
            .allowView(VIEW_ID)
            .allowEditView(VIEW_ID)
            .allowDeleteView(VIEW_ID)
            .allowDeleteView("foobar")
            .canCreateDashboards(true)
            .build();

    private static final ViewDTO TEST_DASHBOARD_VIEW = ViewDTO.builder()
            .id(VIEW_ID)
            .title("test-dashboard")
            .searchId(SEARCH_ID)
            .state(Collections.emptyMap())
            .type(ViewDTO.Type.DASHBOARD)
            .build();

    private static final ViewDTO TEST_SEARCH_VIEW = ViewDTO.builder()
            .id(VIEW_ID)
            .title("test-dashboard")
            .searchId(SEARCH_ID)
            .state(Collections.emptyMap())
            .type(ViewDTO.Type.SEARCH)
            .build();

    private static final Search SEARCH = Search.builder()
            .id(SEARCH_ID)
            .queries(ImmutableSet.of())
            .build();

    @Test
    public void creatingViewAddsCurrentUserAsOwner() throws ValidationException {
        final ViewService viewService = mock(ViewService.class);
        final var dto = ViewDTO.builder().searchId("1").title("2").state(new HashMap<>()).build();
        when(viewService.saveWithOwner(any(), any())).thenReturn(dto);

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );


        viewsResource.create(CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), mockUserContext(), SEARCH_USER);

        final ArgumentCaptor<ViewDTO> viewCaptor = ArgumentCaptor.forClass(ViewDTO.class);
        final ArgumentCaptor<User> ownerCaptor = ArgumentCaptor.forClass(User.class);

        verify(viewService, times(1)).saveWithOwner(viewCaptor.capture(), ownerCaptor.capture());

        assertThat(viewCaptor.getValue().owner()).hasValue("testuser");
        assertThat(ownerCaptor.getValue().getName()).isEqualTo("testuser");
    }

    @Test
    public void throwsExceptionWhenCreatingSearchWithFilterThatUserIsNotAllowedToSee() {
        final ViewsResource viewsResource = createViewsResource(
                mock(ViewService.class),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                searchFilterVisibilityChecker(Collections.singletonList("<<You cannot see this filter>>")),
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        Assertions.assertThatThrownBy(() -> viewsResource.create(CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), mock(UserContext.class), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("View cannot be saved, as it contains Search Filters which you are not privileged to view : [<<You cannot see this filter>>]");
    }

    @Test
    public void throwsExceptionWhenCreatingDashboardWithFilterThatUserIsNotAllowedToSee() {
        final ViewsResource viewsResource = createViewsResource(
                mockViewService(TEST_DASHBOARD_VIEW),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                searchFilterVisibilityChecker(Collections.singletonList("<<You cannot see this filter>>")),
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        Assertions.assertThatThrownBy(() -> viewsResource.create(CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), mock(UserContext.class), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("View cannot be saved, as it contains Search Filters which you are not privileged to view : [<<You cannot see this filter>>]");
    }

    @Test
    public void throwsExceptionWhenUpdatingSearchWithFilterThatUserIsNotAllowedToSee() {
        final ViewsResource viewsResource = createViewsResource(
                mockViewService(TEST_DASHBOARD_VIEW),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                searchFilterVisibilityChecker(Collections.singletonList("<<You cannot see this filter>>")),
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        Assertions.assertThatThrownBy(() -> viewsResource.update(VIEW_ID, CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("View cannot be saved, as it contains Search Filters which you are not privileged to view : [<<You cannot see this filter>>]");
    }

    @Test
    public void updatesSearchSuccessfullyIfInvisibleFilterWasPresentBefore() {
        final ViewService viewService = mockViewService(TEST_SEARCH_VIEW);
        final var dto = ViewDTO.builder().searchId("1").title("2").state(new HashMap<>()).build();
        when(viewService.update(any())).thenReturn(dto);

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                referencedFiltersHelperWithIDs(Collections.singleton("<<Hidden filter, but not added by this update>>")),
                searchFilterVisibilityChecker(Collections.singletonList("<<Hidden filter, but not added by this update>>")),
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        viewsResource.update(VIEW_ID, CreateEntityRequest.create(TEST_SEARCH_VIEW, null), SEARCH_USER);
        verify(viewService).update(TEST_SEARCH_VIEW);
    }

    @Test
    public void throwsExceptionWhenUpdatingDashboardWithFilterThatUserIsNotAllowedToSee() {
        final ViewsResource viewsResource = createViewsResource(
                mockViewService(TEST_DASHBOARD_VIEW),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                searchFilterVisibilityChecker(Collections.singletonList("<<You cannot see this filter>>")),
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        Assertions.assertThatThrownBy(() -> viewsResource.update(VIEW_ID, CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("View cannot be saved, as it contains Search Filters which you are not privileged to view : [<<You cannot see this filter>>]");
    }

    @Test
    public void updatesDashboardSuccessfullyIfInvisibleFilterWasPresentBefore() {
        final ViewService viewService = mockViewService(TEST_DASHBOARD_VIEW);
        final var dto = ViewDTO.builder().searchId("1").title("2").state(new HashMap<>()).build();
        when(viewService.update(any())).thenReturn(dto);

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                referencedFiltersHelperWithIDs(Collections.singleton("<<Hidden filter, but not added by this update>>")),
                searchFilterVisibilityChecker(Collections.singletonList("<<Hidden filter, but not added by this update>>")),
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );
        viewsResource.update(VIEW_ID, CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), SEARCH_USER);
        verify(viewService).update(TEST_DASHBOARD_VIEW);
    }

    @Test
    public void throwsExceptionWhenUpdatingSharingOfViewUserDoesNotOwn() {
        final ViewService viewService = mockViewService(TEST_DASHBOARD_VIEW);

        // the default mock Subject is not permitted to own the entity
        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        final CreateEntityRequest<ViewDTO> request = CreateEntityRequest.create(TEST_DASHBOARD_VIEW, EntityShareRequest.create(ImmutableMap.of()));

        assertThatThrownBy(() -> viewsResource.update(VIEW_ID, request, SEARCH_USER))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("Not authorized to access entity");

        verify(viewService, times(0)).update(any());
    }

    /**
     * Test for security fix in #26715, where we now additionally make sure that the ID from the path and in the body with the entity have to match.
     * We only use the path ID in the end for the update operation but a mismatch can signify a possible malicious request.
     */
    @Test
    public void throwsExceptionWhenUpdatingViewWithPathAndIDMismatch() {
        final ViewService viewService = mockViewService(TEST_DASHBOARD_VIEW);

        // making sure that the invalid view id is different from the view id used in all tests by adding a prefix
        final String INVALID_VIEW_ID = "invalid_" + VIEW_ID;
        final CreateEntityRequest<ViewDTO> request = CreateEntityRequest.create(TEST_DASHBOARD_VIEW.toBuilder().id(INVALID_VIEW_ID).build(), EntityShareRequest.create(ImmutableMap.of()));

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        assertThatThrownBy(() -> viewsResource.update(VIEW_ID, request, SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid update request");

        verify(viewService, times(0)).update(any());
    }


    @Test
    public void updatesSharingWhenUserOwnsView() {
        final ViewService viewService = mockViewService(TEST_DASHBOARD_VIEW);
        when(viewService.update(any())).thenReturn(TEST_DASHBOARD_VIEW);

        final Subject owner = mock(Subject.class);
        when(owner.isPermitted(any(Permission.class))).thenReturn(true);

        final ViewsResource viewsResource = createViewsResource(
                owner,
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        final CreateEntityRequest<ViewDTO> request = CreateEntityRequest.create(TEST_DASHBOARD_VIEW, EntityShareRequest.create(ImmutableMap.of()));

        viewsResource.update(VIEW_ID, request, SEARCH_USER);
        verify(viewService).update(TEST_DASHBOARD_VIEW);
    }

    @Test
    void testVerifyIntegrity() {
        final ViewsResource viewsResource = createViewsResource(
                mock(ViewService.class),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS
        );

        final ViewDTO view = ViewDTO.builder()
                .searchId("123")
                .title("my-search")
                .state(Collections.emptyMap())
                .build();

        final Search search = Search.builder()
                .id("123")
                .build();

        // empty search, nothing to validate, should succeed
        Assertions.assertThatCode(() -> viewsResource.validateSearchProperties(view, search))
                .doesNotThrowAnyException();

        final Search searchWithQuery = search.toBuilder().queries(ImmutableSet.of(Query.builder().id("Q-111").build())).build();
        final ViewDTO viewWithQuery = view.toBuilder().state(Collections.singletonMap("Q-123", ViewStateDTO.builder()
                        .widgets(Collections.emptySet())
                        .widgetMapping(Collections.emptyMap())
                        .widgetPositions(Collections.emptyMap())
                        .build()))
                .build();

        // the query with ID Q-123 is present in the view  state, but the search itself doesn't have it => invalid combination
        assertThatThrownBy(() -> viewsResource.validateSearchProperties(viewWithQuery, searchWithQuery))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Search queries do not correspond to view/state queries, missing query IDs: [Q-123]; search queries: [Q-111]; state queries: [Q-123]");

        final Search searchWithTypes = search.toBuilder().queries(ImmutableSet.of(Query.builder().id("Q-111")
                .searchTypes(ImmutableSet.of(MessageList.builder().id("T-111").build()))
                .build())).build();

        final ViewDTO viewWithWidgets = view.toBuilder().state(Collections.singletonMap("Q-111", ViewStateDTO.builder()
                .widgetMapping(Collections.singletonMap("W-123", Collections.singleton("T-123")))
                .widgetPositions(Collections.emptyMap())
                .widgets(Collections.emptySet())
                .build())).build();

        // view contains widget mappings for type T-123, but the search knows only a type T-111 => invalid
        assertThatThrownBy(() -> viewsResource.validateSearchProperties(viewWithWidgets, searchWithTypes))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("missing searches [T-123]; search types: [T-111]; state types: [T-123]");


        final Search searchWithValidTypes = search.toBuilder().queries(ImmutableSet.of(Query.builder().id("Q-111")
                .searchTypes(ImmutableSet.of(MessageList.builder().id("T-123").build()))
                .build())).build();

        final ViewDTO viewWithWidgetPositions = view.toBuilder()
                .state(Collections.singletonMap("Q-111", ViewStateDTO.builder()
                        .widgets(Collections.singleton(WidgetDTO.builder()
                                .id("W-123")
                                .type("my-type")
                                .config(UnknownWidgetConfigDTO.create(Collections.emptyMap()))
                                .build()))
                        .widgetPositions(Collections.singletonMap("W-111",
                                WidgetPositionDTO.Builder.create()
                                        .col(Position.fromInt(1))
                                        .row(Position.fromInt(1))
                                        .height(Position.fromInt(100))
                                        .width(Position.fromInt(100))
                                        .build()))
                        .widgetMapping(Collections.singletonMap("W-123", Collections.singleton("T-123")))
                        .build())).build();

        assertThatThrownBy(() -> viewsResource.validateSearchProperties(viewWithWidgetPositions, searchWithValidTypes))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Widget positions don't correspond to widgets, missing widget positions [W-123]; widget IDs: [W-123]; widget positions: [W-111]");
    }

    @Test
    public void shouldNotCreateADashboardWithoutPermission() {
        final ViewsResource viewsResource = createViewsResource(
                mock(ViewService.class),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS
        );

        final SearchUser user = TestSearchUser.builder()
                .canCreateDashboards(false)
                .build();

        assertThatThrownBy(() -> viewsResource.create(CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), mock(UserContext.class), user))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    public void invalidObjectIdReturnsViewNotFoundException() {
        final ViewsResource viewsResource = createViewsResource(
                mock(ViewService.class),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS
        );

        assertThatThrownBy(() -> viewsResource.get("invalid", SEARCH_USER))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    public void deletingDashboardTriggersEvent() {
        final ViewService viewService = mock(ViewService.class);
        final ClusterEventBus clusterEventBus = mock(ClusterEventBus.class);

        final ViewDTO view = ViewDTO.builder()
                .id("foobar")
                .type(ViewDTO.Type.DASHBOARD)
                .searchId(SEARCH_ID)
                .title("my-dashboard")
                .state(Collections.emptyMap())
                .build();

        when(viewService.get("foobar")).thenReturn(Optional.of(view));


        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                clusterEventBus,
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS
        );

        viewsResource.delete("foobar", SEARCH_USER);

        final ArgumentCaptor<DashboardDeletedEvent> eventCaptor = ArgumentCaptor.forClass(DashboardDeletedEvent.class);
        verify(clusterEventBus, times(1)).post(eventCaptor.capture());
        final DashboardDeletedEvent dashboardDeletedEvent = eventCaptor.getValue();

        assertThat(dashboardDeletedEvent.dashboardId()).isEqualTo("foobar");
    }

    @Test
    public void creatingViewIgnoresClientSuppliedScope() {
        final ViewService viewService = mock(ViewService.class);
        final var dto = ViewDTO.builder().searchId("1").title("2").state(new HashMap<>()).build();
        when(viewService.saveWithOwner(any(), any())).thenReturn(dto);

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        viewsResource.create(CreateEntityRequest.create(TEST_DASHBOARD_VIEW.toBuilder().scope("ILLUMINATE").build(), null), mockUserContext(), SEARCH_USER);

        final ArgumentCaptor<ViewDTO> viewCaptor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).saveWithOwner(viewCaptor.capture(), any());
        assertThat(viewCaptor.getValue().scope()).isEqualTo(DefaultEntityScope.NAME);
    }

    @Test
    public void updatingImmutableViewReturnsBadRequest() {
        final ViewService viewService = mockViewService(TEST_DASHBOARD_VIEW);
        when(viewService.update(any())).thenThrow(new IllegalArgumentException("Immutable entity cannot be modified"));

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                SEARCH
        );

        assertThatThrownBy(() -> viewsResource.update(VIEW_ID, CreateEntityRequest.create(TEST_DASHBOARD_VIEW, null), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Immutable entity cannot be modified");
    }

    @Test
    public void deletingImmutableViewReturnsBadRequestAndDoesNotTriggerEvent() {
        final ViewService viewService = mock(ViewService.class);
        final ClusterEventBus clusterEventBus = mock(ClusterEventBus.class);
        final ViewDTO view = ViewDTO.builder()
                .id("foobar")
                .type(ViewDTO.Type.DASHBOARD)
                .searchId(SEARCH_ID)
                .title("my-dashboard")
                .state(Collections.emptyMap())
                .build();
        when(viewService.get("foobar")).thenReturn(Optional.of(view));
        doThrow(new IllegalArgumentException("Immutable entity cannot be modified")).when(viewService).delete("foobar");

        final ViewsResource viewsResource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                clusterEventBus,
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS
        );

        assertThatThrownBy(() -> viewsResource.delete("foobar", SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Immutable entity cannot be modified");
        verify(clusterEventBus, never()).post(any());
    }

    @Test
    public void testViewResolver() {
        // Setup
        final String resolverName = "test-resolver";
        final Map<String, ViewResolver> viewResolvers = new HashMap<>();
        viewResolvers.put(resolverName, new TestableFixedViewResolver(TEST_DASHBOARD_VIEW));

        final ViewsResource testResource = createViewsResource(
                mock(ViewService.class),
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                viewResolvers
        );

        // Verify that view for valid id is found.
        Assertions.assertThat(testResource.get(resolverName + ViewResolverDecoder.SEPARATOR + VIEW_ID, SEARCH_USER).id()).isEqualTo(VIEW_ID);


        // Verify error paths for invalid resolver names and view ids.
        Assertions.assertThatThrownBy(() -> testResource.get("invalid-resolver-name" + ViewResolverDecoder.SEPARATOR + VIEW_ID, SEARCH_USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Failed to find view resolver: invalid-resolver-name");

        Assertions.assertThatThrownBy(() -> testResource.get(resolverName + ViewResolverDecoder.SEPARATOR + "invalid-view-id", SEARCH_USER))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("Failed to resolve view:test-resolver__invalid-view-id");
    }

    private static final String QUERY_ID = "Q1";
    private static final String WIDGET_ID = "W1";
    private static final String SEARCH_TYPE_ID = "T1";
    private static final String FILTER_ID = "filter-id-1";

    private static Search searchWithQuery() {
        return Search.builder()
                .id(SEARCH_ID)
                .queries(ImmutableSet.of(
                        Query.builder()
                                .id(QUERY_ID)
                                .searchTypes(ImmutableSet.of(MessageList.builder().id(SEARCH_TYPE_ID).build()))
                                .build()))
                .build();
    }

    private static ViewStateDTO stateWithFilter(final UsedSearchFilter filter) {
        final WidgetDTO widget = WidgetDTO.builder()
                .id(WIDGET_ID)
                .type("MESSAGES")
                .config(UnknownWidgetConfigDTO.create(Collections.emptyMap()))
                .filters(List.of(filter))
                .build();
        final WidgetPositionDTO position = WidgetPositionDTO.Builder.create()
                .col(Position.fromInt(1))
                .row(Position.fromInt(1))
                .height(Position.fromInt(100))
                .width(Position.fromInt(100))
                .build();
        return ViewStateDTO.builder()
                .widgets(Collections.singleton(widget))
                .widgetMapping(Collections.singletonMap(WIDGET_ID, Collections.singleton(SEARCH_TYPE_ID)))
                .widgetPositions(Collections.singletonMap(WIDGET_ID, position))
                .build();
    }

    private static ViewDTO viewWithState(final ViewStateDTO state) {
        return ViewDTO.builder()
                .id(VIEW_ID)
                .title("test-view")
                .searchId(SEARCH_ID)
                .type(ViewDTO.Type.SEARCH)
                .state(Collections.singletonMap(QUERY_ID, state))
                .build();
    }

    private static ViewDTO viewWithEmptyState(final int length) {
        final WidgetDTO widget = WidgetDTO.builder()
                .id(WIDGET_ID)
                .type("MESSAGES")
                .config(UnknownWidgetConfigDTO.create(Collections.emptyMap()))
                .emptyState("a".repeat(length))
                .build();
        final ViewStateDTO state = ViewStateDTO.builder()
                .widgets(Collections.singleton(widget))
                .widgetMapping(Collections.singletonMap(WIDGET_ID, Collections.singleton(SEARCH_TYPE_ID)))
                .widgetPositions(Collections.singletonMap(WIDGET_ID, WidgetPositionDTO.Builder.create()
                        .col(Position.fromInt(1))
                        .row(Position.fromInt(1))
                        .height(Position.fromInt(100))
                        .width(Position.fromInt(100))
                        .build()))
                .build();
        return viewWithState(state);
    }

    private ViewsResource resourceForEmptyStateTests(final ViewService viewService) {
        return createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                searchWithQuery()
        );
    }

    @Test
    public void rejectsOverlongEmptyState() {
        final ViewDTO view = viewWithEmptyState(WidgetDTO.MAX_EMPTY_STATE_LENGTH + 1);
        final ViewsResource createResource = resourceForEmptyStateTests(mock(ViewService.class));
        final ViewsResource updateResource = resourceForEmptyStateTests(mockViewService(TEST_SEARCH_VIEW));

        assertThatThrownBy(() -> createResource.create(CreateEntityRequest.create(view, null), mockUserContext(), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(WIDGET_ID);
        assertThatThrownBy(() -> updateResource.update(VIEW_ID, CreateEntityRequest.create(view, null), SEARCH_USER))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining(WIDGET_ID);
    }

    @Test
    public void acceptsEmptyStateOfMaximumLength() throws Exception {
        final ViewDTO view = viewWithEmptyState(WidgetDTO.MAX_EMPTY_STATE_LENGTH);
        final ViewService createService = mock(ViewService.class);
        when(createService.saveWithOwner(any(), any())).thenReturn(TEST_SEARCH_VIEW);
        final ViewService updateService = mockViewService(TEST_SEARCH_VIEW);
        when(updateService.update(any())).thenReturn(TEST_SEARCH_VIEW);

        resourceForEmptyStateTests(createService).create(CreateEntityRequest.create(view, null), mockUserContext(), SEARCH_USER);
        resourceForEmptyStateTests(updateService).update(VIEW_ID, CreateEntityRequest.create(view, null), SEARCH_USER);

        verify(createService).saveWithOwner(any(), any());
        verify(updateService).update(any());
    }

    @Test
    public void stripsReferencedFiltersButKeepsNegationAndDisabledOnCreate() throws Exception {
        final ViewService viewService = mock(ViewService.class);
        when(viewService.saveWithOwner(any(), any())).thenReturn(TEST_SEARCH_VIEW);

        final ReferencedQueryStringSearchFilter fullFilter = ReferencedQueryStringSearchFilter.builder()
                .id(FILTER_ID)
                .title("My Filter")
                .description("Some description")
                .queryString("http_method:GET")
                .negation(true)
                .disabled(true)
                .build();

        final ViewsResource resource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                searchWithQuery()
        );

        resource.create(CreateEntityRequest.create(viewWithState(stateWithFilter(fullFilter)), null), mockUserContext(), SEARCH_USER);

        final ArgumentCaptor<ViewDTO> captor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).saveWithOwner(captor.capture(), any());

        final List<UsedSearchFilter> savedFilters = captor.getValue()
                .state().get(QUERY_ID)
                .widgets().iterator().next()
                .filters();

        assertThat(savedFilters).hasSize(1);
        assertThat(savedFilters.getFirst()).isInstanceOf(ReferencedQueryStringSearchFilter.class);
        final ReferencedQueryStringSearchFilter savedFilter = (ReferencedQueryStringSearchFilter) savedFilters.getFirst();
        assertThat(savedFilter.id()).isEqualTo(FILTER_ID);
        assertThat(savedFilter.title()).isNull();
        assertThat(savedFilter.description()).isNull();
        assertThat(savedFilter.queryString()).isNull();
        assertThat(savedFilter.negation()).isTrue();
        assertThat(savedFilter.disabled()).isTrue();
    }

    @Test
    public void stripsReferencedFiltersButKeepsNegationAndDisabledOnUpdate() {
        final ViewService viewService = mockViewService(TEST_SEARCH_VIEW);
        when(viewService.update(any())).thenReturn(TEST_SEARCH_VIEW);

        final ReferencedQueryStringSearchFilter fullFilter = ReferencedQueryStringSearchFilter.builder()
                .id(FILTER_ID)
                .title("My Filter")
                .description("Some description")
                .queryString("http_method:GET")
                .negation(true)
                .disabled(true)
                .build();

        final ViewsResource resource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                searchWithQuery()
        );

        resource.update(VIEW_ID, CreateEntityRequest.create(viewWithState(stateWithFilter(fullFilter)), null), SEARCH_USER);

        final ArgumentCaptor<ViewDTO> captor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).update(captor.capture());

        final List<UsedSearchFilter> savedFilters = captor.getValue()
                .state().get(QUERY_ID)
                .widgets().iterator().next()
                .filters();

        assertThat(savedFilters).hasSize(1);
        assertThat(savedFilters.getFirst()).isInstanceOf(ReferencedQueryStringSearchFilter.class);
        final ReferencedQueryStringSearchFilter savedFilter = (ReferencedQueryStringSearchFilter) savedFilters.getFirst();
        assertThat(savedFilter.id()).isEqualTo(FILTER_ID);
        assertThat(savedFilter.title()).isNull();
        assertThat(savedFilter.description()).isNull();
        assertThat(savedFilter.queryString()).isNull();
        assertThat(savedFilter.negation()).isTrue();
        assertThat(savedFilter.disabled()).isTrue();
    }

    @Test
    public void leavesInlineFiltersUnchangedOnCreate() throws Exception {
        final ViewService viewService = mock(ViewService.class);
        when(viewService.saveWithOwner(any(), any())).thenReturn(TEST_SEARCH_VIEW);

        final InlineQueryStringSearchFilter inlineFilter = InlineQueryStringSearchFilter.builder()
                .queryString("http_method:POST")
                .title("My Inline Filter")
                .negation(false)
                .disabled(false)
                .build();

        final ViewsResource resource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                searchWithQuery()
        );

        resource.create(CreateEntityRequest.create(viewWithState(stateWithFilter(inlineFilter)), null), mockUserContext(), SEARCH_USER);

        final ArgumentCaptor<ViewDTO> captor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).saveWithOwner(captor.capture(), any());

        final List<UsedSearchFilter> savedFilters = captor.getValue()
                .state().get(QUERY_ID)
                .widgets().iterator().next()
                .filters();

        assertThat(savedFilters).hasSize(1);
        assertThat(savedFilters.getFirst()).isEqualTo(inlineFilter);
    }

    @Test
    public void leavesInlineFiltersUnchangedOnUpdate() {
        final ViewService viewService = mockViewService(TEST_SEARCH_VIEW);
        when(viewService.update(any())).thenReturn(TEST_SEARCH_VIEW);

        final InlineQueryStringSearchFilter inlineFilter = InlineQueryStringSearchFilter.builder()
                .queryString("http_method:POST")
                .title("My Inline Filter")
                .negation(false)
                .disabled(false)
                .build();

        final ViewsResource resource = createViewsResource(
                viewService,
                mock(StartPageService.class),
                mock(RecentActivityService.class),
                mock(ClusterEventBus.class),
                new ReferencedSearchFiltersHelper(),
                EMPTY_SEARCH_FILTER_VISIBILITY_CHECKER,
                EMPTY_VIEW_RESOLVERS,
                searchWithQuery()
        );

        resource.update(VIEW_ID, CreateEntityRequest.create(viewWithState(stateWithFilter(inlineFilter)), null), SEARCH_USER);

        final ArgumentCaptor<ViewDTO> captor = ArgumentCaptor.forClass(ViewDTO.class);
        verify(viewService).update(captor.capture());

        final List<UsedSearchFilter> savedFilters = captor.getValue()
                .state().get(QUERY_ID)
                .widgets().iterator().next()
                .filters();

        assertThat(savedFilters).hasSize(1);
        assertThat(savedFilters.get(0)).isEqualTo(inlineFilter);
    }

    private ViewsResource createViewsResource(final ViewService viewService, final StartPageService startPageService, final RecentActivityService recentActivityService, final ClusterEventBus clusterEventBus, ReferencedSearchFiltersHelper referencedSearchFiltersHelper, SearchFilterVisibilityChecker searchFilterVisibilityChecker, final Map<String, ViewResolver> viewResolvers, Search... existingSearches) {
        return createViewsResource(mock(Subject.class), viewService, startPageService, recentActivityService, clusterEventBus, referencedSearchFiltersHelper, searchFilterVisibilityChecker, viewResolvers, existingSearches);
    }

    private ViewsResource createViewsResource(final Subject subject, final ViewService viewService, final StartPageService startPageService, final RecentActivityService recentActivityService, final ClusterEventBus clusterEventBus, ReferencedSearchFiltersHelper referencedSearchFiltersHelper, SearchFilterVisibilityChecker searchFilterVisibilityChecker, final Map<String, ViewResolver> viewResolvers, Search... existingSearches) {

        final SearchDomain searchDomain = mock(SearchDomain.class);
        for (Search search : existingSearches) {
            when(searchDomain.getForUser(eq(search.id()), eq(SEARCH_USER))).thenReturn(Optional.of(search));
        }

        return new ViewsResource(viewService, startPageService, recentActivityService, clusterEventBus, searchDomain,
                viewResolvers, searchFilterVisibilityChecker, referencedSearchFiltersHelper,
                mock(AuditEventSender.class), mock(ObjectMapper.class), mock(EntitySharesService.class), mock(EntitySourceService.class)) {
            @Override
            protected Subject getSubject() {
                return subject;
            }

            @Override
            protected User getCurrentUser() {
                return mock(User.class);
            }
        };
    }

    private static ViewService mockViewService(ViewDTO existingView) {
        final ViewService viewService = mock(ViewService.class);
        when(viewService.get(existingView.id())).thenReturn(Optional.of(existingView));
        return viewService;
    }


    private UserContext mockUserContext() {
        final UserImpl testUser = new UserImpl(mock(PasswordAlgorithmFactory.class), new Permissions(ImmutableSet.of()),
                mock(ClusterConfigService.class), new ObjectMapperProvider().get(), ImmutableMap.of("username", "testuser"));
        final UserContext userContext = mock(UserContext.class);
        when(userContext.getUser()).thenReturn(testUser);
        return userContext;
    }

    private static ReferencedSearchFiltersHelper referencedFiltersHelperWithIDs(final Set<String> ids) {
        return new ReferencedSearchFiltersHelper() {
            @Override
            public Set<String> getReferencedSearchFiltersIds(Collection<UsesSearchFilters> searchFiltersOwners) {
                return ids;
            }
        };
    }

    private static SearchFilterVisibilityChecker searchFilterVisibilityChecker(List<String> hiddenSearchFilterIds) {
        return new SearchFilterVisibilityChecker() {
            @Override
            public SearchFilterVisibilityCheckStatus checkSearchFilterVisibility(Predicate<String> readPermissionPredicate, Collection<String> referencedSearchFiltersIds) {
                return new SearchFilterVisibilityCheckStatus(hiddenSearchFilterIds);
            }
        };
    }
}
