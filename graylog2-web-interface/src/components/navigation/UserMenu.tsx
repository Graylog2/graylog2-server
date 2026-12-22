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
import React, { useContext } from 'react';
import { useTranslation } from 'react-i18next';
import styled, { css } from 'styled-components';

import { Icon, LinkContainer } from 'components/common';
import { NavDropdown, MenuItem } from 'components/bootstrap';
import Routes from 'routing/Routes';
import useCurrentUser from 'hooks/useCurrentUser';
import Menu from 'components/bootstrap/Menu';
import useLogout from 'hooks/useLogout';
import NavIcon from 'components/navigation/NavIcon';
import UserPreferencesContext from 'contexts/UserPreferencesContext';
import { availableLanguages, getLanguage } from 'locales/languages';
import LanguageLabel from 'components/users/languages/LanguageLabel';
import applyLanguage, { saveReadOnlyUserLanguage } from 'util/applyLanguage';

import ThemeModeToggle from './ThemeModeToggle';

const FullName = styled.span`
  text-transform: uppercase;
  font-weight: 700;
`;

const LanguageRow = styled.span(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    gap: ${theme.spacings.xs};
    min-width: 220px;
  `,
);

const CurrentLanguage = styled.span(
  ({ theme }) => css`
    display: flex;
    align-items: center;
    gap: ${theme.spacings.xxs};
    margin-left: auto;
    color: ${theme.colors.text.secondary};
  `,
);

const UserMenu = () => {
  const { fullName, readOnly, id: userId } = useCurrentUser();
  const { language } = useContext(UserPreferencesContext);
  const route = readOnly ? Routes.SYSTEM.USERS.show(userId) : Routes.SYSTEM.USERS.edit(userId);
  const { t, i18n } = useTranslation('navigation');
  const label = readOnly ? t('user_menu.show_profile') : t('user_menu.edit_profile');

  const onLogoutClicked = useLogout();
  // Read-only users, like the built-in admin, can't save preferences. They pick their language right here and it
  // is kept in the browser, so the current language is the one that is active.
  const currentLanguage = readOnly ? i18n.language : language;
  const onSelectLanguage = (code: string) => {
    saveReadOnlyUserLanguage(code);
    // If the language can't be applied, the current one stays active.
    applyLanguage(code).catch(() => {});
  };

  return (
    <NavDropdown title={<NavIcon type="user_menu" />} hoverTitle={t('user_menu.title', { name: fullName })} noCaret>
      <Menu.Label>
        <FullName>{fullName}</FullName>
      </Menu.Label>
      <MenuItem divider />
      <Menu.Label>
        <ThemeModeToggle />
      </Menu.Label>
      <MenuItem divider />
      {readOnly ? (
        <>
          <Menu.Label>{t('user_menu.language')}</Menu.Label>
          {availableLanguages().map(({ code }) => (
            <MenuItem key={code} active={code === currentLanguage} onClick={() => onSelectLanguage(code)}>
              <LanguageLabel language={getLanguage(code)} showBeta />
            </MenuItem>
          ))}
        </>
      ) : (
        <LinkContainer to={Routes.SYSTEM.USERS.edit(userId, 'preferences')}>
          <MenuItem icon="translate">
            <LanguageRow>
              {t('user_menu.language')}
              <CurrentLanguage>
                <LanguageLabel language={getLanguage(currentLanguage)} />
                <Icon name="chevron_right" />
              </CurrentLanguage>
            </LanguageRow>
          </MenuItem>
        </LinkContainer>
      )}
      <MenuItem divider />
      <LinkContainer to={route}>
        <MenuItem>{label}</MenuItem>
      </LinkContainer>
      <MenuItem onClick={onLogoutClicked} icon="logout">
        {t('user_menu.log_out')}
      </MenuItem>
    </NavDropdown>
  );
};

export default UserMenu;
