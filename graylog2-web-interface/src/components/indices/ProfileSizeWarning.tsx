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
import React from 'react';

import ProductName from 'brand-customization/ProductName';
import { Alert } from 'components/bootstrap';
import useProfile from 'components/indices/IndexSetFieldTypeProfiles/hooks/useProfile';

const ProfileSizeWarning = ({ profileId, fieldLimit }: { profileId: string; fieldLimit: number }) => {
  const { data: profile } = useProfile(profileId);
  const mappingCount = profile.customFieldMappings?.length ?? 0;

  if (mappingCount < fieldLimit) {
    return null;
  }

  return (
    <Alert bsStyle="warning">
      This field type profile has {mappingCount} mappings, as many as or more than the limit of {fieldLimit} fields.
      Together with the internal fields of <ProductName />, indices created with it exceed the limit. Remove mappings
      from the profile or raise the field limit before saving.
    </Alert>
  );
};

export default ProfileSizeWarning;
