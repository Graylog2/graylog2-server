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

import { useMemo } from 'react';
import type { PluginNavigation } from 'graylog-web-plugin/plugin';

import usePermissions from 'hooks/usePermissions';
import usePluginEntities from 'hooks/usePluginEntities';
import { DEFAULT_SECURITY_NAV_ITEM } from 'components/security/bindings';
import DEFAULT_ENTERPRISE_NAV_ITEM from 'components/navigation/DefaultEnterpriseNavItem';
import sortNavigationItems from 'components/navigation/util/sortNavigationItems';

import mergeAndSortNavigationItems from './util/mergeAndSortNavigationItems';

const pluginMenuItemExists = (navigationItems: Array<PluginNavigation>, description: string) => {
  if (!navigationItems?.length) {
    return false;
  }

  return !!navigationItems.find((value) => value.description?.toLowerCase() === description.toLowerCase());
};

const usePluginLicenseValid = (navigationItems: Array<PluginNavigation>, description: string) => {
  if (!navigationItems?.length) return false;
  const menuItem = navigationItems.find((value) => value.description?.toLowerCase() === description.toLowerCase());

  return menuItem && Object.keys(menuItem).includes('useCondition') ? menuItem.useCondition() : true;
};

const useNavigationItems = () => {
  const { isPermitted } = usePermissions();
  const allNavigationItems = usePluginEntities('navigation');
  const navigationItems = useMemo(() => mergeAndSortNavigationItems(allNavigationItems), [allNavigationItems]);

  const securityLicenseInvalid = !usePluginLicenseValid(navigationItems, DEFAULT_SECURITY_NAV_ITEM.description);

  return useMemo(() => {
    // Copying the items, because `usePluginLicenseValid` needs to find the original ones on every render.
    const result = [...navigationItems];
    const enterpriseMenuIsMissing = !pluginMenuItemExists(navigationItems, DEFAULT_ENTERPRISE_NAV_ITEM.description);
    const securityMenuIsMissing = !pluginMenuItemExists(navigationItems, DEFAULT_SECURITY_NAV_ITEM.description);
    const isPermittedToEnterpriseOrSecurity = isPermitted(['licenseinfos:read']);

    if (enterpriseMenuIsMissing && isPermittedToEnterpriseOrSecurity) {
      // no enterprise plugin menu, so we will add one
      result.push(DEFAULT_ENTERPRISE_NAV_ITEM);
    }

    if ((securityMenuIsMissing && isPermittedToEnterpriseOrSecurity) || securityLicenseInvalid) {
      // no security plugin menu, so we will add one
      if (!securityMenuIsMissing) {
        // remove the existing security menu item
        result.splice(
          result.findIndex((item) => item.description === DEFAULT_SECURITY_NAV_ITEM.description),
          1,
        );
      }

      result.push(DEFAULT_SECURITY_NAV_ITEM);
    }

    return sortNavigationItems<PluginNavigation>(result);
  }, [navigationItems, isPermitted, securityLicenseInvalid]);
};

export default useNavigationItems;
