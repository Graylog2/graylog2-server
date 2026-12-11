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
import type { DefaultTheme } from 'styled-components';
import styled, { css } from 'styled-components';

import { Card, Carousel, Sanitize, Timestamp } from 'components/common';
import type { FeedItem, FeedMediaContent } from 'components/content-stream/hook/useContentStream';
import useSendTelemetry from 'logic/telemetry/useSendTelemetry';
import { TELEMETRY_EVENT_TYPE } from 'logic/telemetry/Constants';

type Props = {
  feed: FeedItem;
};

const StyledImage = styled.img(
  ({ theme }: { theme: DefaultTheme }) => css`
    max-width: 100%;
    width: 100%;
    object-fit: contain;
    border-radius: ${theme.spacings.xxs} ${theme.spacings.xxs} 0 0;
  `,
);
const StyledCard = styled(Card)`
  display: flex;
  flex-direction: column;
  height: 100%;
`;

const Title = styled.a(
  ({ theme }: { theme: DefaultTheme }) => css`
    flex-grow: 1;
    font-weight: bold;
    margin: ${theme.spacings.sm} 0;
  `,
);

const getImage = (media: FeedMediaContent | Array<FeedMediaContent>) =>
  Array.isArray(media) ? media?.[0]?.attr_url : media?.attr_url;

const ContentStreamNewsItem = ({ feed }: Props) => {
  const sendTelemetry = useSendTelemetry('content-stream');

  const handleSendTelemetry = () => {
    sendTelemetry(TELEMETRY_EVENT_TYPE.CONTENTSTREAM.ARTICLE_CLICKED, {
      app_pathname: 'welcome',
      event_details: {
        title: feed?.title,
        link: feed?.link,
      },
    });
  };

  return (
    <Carousel.Slide>
      <StyledCard>
        <a href={feed?.link} onClick={() => handleSendTelemetry()} target="_blank" rel="noreferrer">
          <StyledImage src={getImage(feed?.['media:content'])} alt={feed?.title} />
        </a>

        <Title href={feed?.link} target="_blank" onClick={() => handleSendTelemetry()} rel="noreferrer">
          <Sanitize html={feed?.title} />
        </Title>
        <Timestamp dateTime={feed?.pubDate} format="shortReadable" />
      </StyledCard>
    </Carousel.Slide>
  );
};

export default ContentStreamNewsItem;
