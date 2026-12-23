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
import * as React from 'react';
import { useMemo } from 'react';
import styled, { css } from 'styled-components';
import DOMPurify from 'dompurify';

import LoginBox from 'components/login/LoginBox';
import TerrainBackground from 'components/login/TerrainBackground';
import { Sanitize } from 'components/common';
import PublicNotifications from 'components/common/PublicNotifications';
import defaultBackgroundImage from 'images/auth/login-bg.svg';
import { Logo } from 'components/navigation/NavigationBrand';
import AppConfig from 'util/AppConfig';
import useThemes from 'theme/hooks/useThemes';
import useCustomLogo from 'brand-customization/useCustomLogo';
import useProductName from 'brand-customization/useProductName';

const LogoContainer = styled.div`
  display: block;
  width: auto;
  margin: auto;

  svg {
    width: 100%;
    min-height: 120px;
    height: 8vh;
  }
`;

const Background = styled.div`
  position: relative;
  height: 100vh;
  width: 100%;
`;

const BackgroundImage = styled.div<{ $backgroundImage: string }>(
  ({ $backgroundImage }) => css`
    z-index: -1;
    position: absolute;
    inset: 0;
    background-image: url(${$backgroundImage});
    background-position: center;
    background-size: cover;
  `,
);

// Recreates the colors of the default background image without its hexagons, which clash with the terrain.
const BackgroundGradient = styled.div`
  z-index: -1;
  position: absolute;
  inset: 0;
  background:
    linear-gradient(135deg, rgb(3 194 255 / 48%), rgb(2 116 153 / 0%) 22.5%),
    linear-gradient(116deg, rgb(3 194 255 / 48%), rgb(2 116 153 / 0%) 51%),
    linear-gradient(129deg, #12182b 61%, #25267c);
`;

const BackgroundText = styled.div`
  z-index: -1;
  display: flex;
  flex-direction: column;
  position: absolute;
  vertical-align: middle;
  justify-content: center;
  height: 100%;
  width: 100%;
  padding: 0 30px;
`;

const NotificationsContainer = styled.div`
  position: absolute;
  top: 0;
  margin-top: 5px;
  width: 100%;
`;

const LoginContainer = styled.div`
  display: flex;
  flex: 1 1 0%;
  flex-direction: row;
  min-width: 100%;
  min-height: 100%;
`;

const TextContainer = styled.div`
  vertical-align: middle;
  justify-content: center;
  place-self: center center;
  height: auto;
`;

const WelcomeMessage = styled.strong(
  ({ theme }) => css`
    display: block;
    font-size: ${theme.fonts.size.extraLarge};
    font-weight: 800;
    margin-top: 1.5rem;
    margin-bottom: 1.5rem;
  `,
);

const CustomLogo = styled.div`
  svg {
    width: 100%;
    height: 200px;
  }
`;

const useLoginCustomLogo = () => {
  const { colorScheme } = useThemes('dark', false);

  return useCustomLogo(colorScheme);
};

const CustomizableLogo = () => {
  const customLogo = useLoginCustomLogo();

  return customLogo ? (
    <CustomLogo>
      <Sanitize html={customLogo} />
    </CustomLogo>
  ) : (
    <LogoContainer>
      <Logo color="#03C3FF" />
    </LogoContainer>
  );
};

const sanitize = (content: string) =>
  DOMPurify.sanitize(content, { USE_PROFILES: { svg: true }, ADD_TAGS: ['use'], ADD_ATTR: ['xlink:href'] });

type Props = {
  children: React.ReactNode;
};

const svgDataUrl = (content: string) => `data:image/svg+xml;base64,${Buffer.from(content).toString('base64')}`;
const useCustomLoginBackground = () =>
  useMemo(
    () =>
      AppConfig.branding()?.login?.background
        ? svgDataUrl(sanitize(AppConfig.branding()?.login?.background))
        : undefined,
    [],
  );

const useShowLogo = () => useMemo(() => AppConfig.branding()?.login?.show_logo ?? true, []);

const LoginChrome = ({ children }: Props) => {
  const productName = useProductName();
  const customLoginBackground = useCustomLoginBackground();
  const showLogo = useShowLogo();
  const customLogo = useLoginCustomLogo();
  const showTerrain = !customLoginBackground && !customLogo;

  return (
    <LoginContainer>
      <LoginBox>
        <WelcomeMessage>Welcome to {productName}</WelcomeMessage>
        {children}
      </LoginBox>
      <Background>
        <NotificationsContainer>
          <PublicNotifications login />
        </NotificationsContainer>
        {showTerrain ? (
          <>
            <BackgroundGradient />
            <TerrainBackground />
          </>
        ) : (
          <BackgroundImage $backgroundImage={customLoginBackground ?? defaultBackgroundImage} />
        )}
        <BackgroundText>
          {showLogo && (
            <TextContainer>
              <CustomizableLogo />
            </TextContainer>
          )}
        </BackgroundText>
      </Background>
    </LoginContainer>
  );
};

export default LoginChrome;
