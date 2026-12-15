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
import { useEffect, useRef, useState } from 'react';
import styled, { css, useTheme } from 'styled-components';

import type { VisualizationComponentProps } from 'views/components/aggregationbuilder/AggregationBuilder';
import { makeVisualization, retrieveChartData } from 'views/components/aggregationbuilder/AggregationBuilder';
import VegaVisualizationConfig from 'views/logic/aggregationbuilder/visualizations/VegaVisualizationConfig';

import buildVegaSpec, { parseVegaSpec, VEGA_DATA_NAME } from './buildVegaSpec';
import isUrlAllowlisted from './isUrlAllowlisted';
import renderVega from './renderVega';
import toVegaRecords from './toVegaRecords';
import vegaThemeConfig from './vegaThemeConfig';

const Wrapper = styled.div`
  position: relative;
  height: 100%;
  width: 100%;
`;

const BlockedUrlsNotice = styled.div(
  ({ theme }) => css`
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    padding: ${theme.spacings.xs};
    background: ${theme.colors.global.contentBackground};
    color: ${theme.colors.text.secondary};
    font-size: ${theme.fonts.size.small};
    word-break: break-all;
  `,
);

const Container = styled.div<{ $height: number; $width: number; $hidden: boolean }>(
  ({ $height, $width, $hidden }) => css`
    display: ${$hidden ? 'none' : 'block'};
    height: ${$height ? `${$height}px` : '100%'};
    width: ${$width ? `${$width}px` : '100%'};
  `,
);

const Message = styled.div(
  ({ theme }) => css`
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: ${theme.spacings.xs};
    height: 100%;
    width: 100%;
    padding: ${theme.spacings.md};
    color: ${theme.colors.text.secondary};
    text-align: center;
    overflow: auto;
  `,
);

const dataFieldNames = (config: VisualizationComponentProps['config']) => [
  ...config.rowPivots.flatMap((pivot) => pivot.fields),
  ...config.columnPivots.flatMap((pivot) => pivot.fields),
  ...config.series.map((series) => series.effectiveName),
];

const VegaVisualization = makeVisualization(({ config, data, height, width }: VisualizationComponentProps) => {
  const theme = useTheme();
  const containerRef = useRef<HTMLDivElement>(null);
  const [renderError, setRenderError] = useState<string | undefined>();
  const [blockedUrls, setBlockedUrls] = useState<Array<string>>([]);
  const specString = (
    (config.visualizationConfig as VegaVisualizationConfig) ?? VegaVisualizationConfig.empty()
  ).spec.trim();
  const { spec, error: parseError } = specString ? parseVegaSpec(specString) : { spec: undefined, error: undefined };

  useEffect(() => {
    if (!spec || !containerRef.current) return undefined;

    let cancelled = false;
    let view: Awaited<ReturnType<typeof renderVega>> | undefined;
    const records = toVegaRecords(retrieveChartData(data), config);

    const onBlocked = (url: string) => {
      if (!cancelled) setBlockedUrls((urls) => (urls.includes(url) ? urls : [...urls, url]));
    };

    setRenderError(undefined);
    setBlockedUrls([]);

    renderVega(
      containerRef.current,
      buildVegaSpec(spec, records, width, height),
      vegaThemeConfig(theme),
      isUrlAllowlisted,
      onBlocked,
    )
      .then((renderedView) => {
        if (cancelled) {
          renderedView.finalize();
        } else {
          view = renderedView;
        }
      })
      .catch((e: Error) => {
        if (!cancelled) setRenderError(e.message);
      });

    return () => {
      cancelled = true;
      view?.finalize();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [specString, data, config, width, height, theme]);

  const error = parseError ?? renderError;

  return (
    <Wrapper>
      {!specString && (
        <Message>
          <span>Enter a Vega specification in the widget configuration.</span>
          <span>
            The aggregation is available as data set <code>{VEGA_DATA_NAME}</code> with the fields{' '}
            <code>{dataFieldNames(config).join(', ')}</code>.
          </span>
        </Message>
      )}
      {error && (
        <Message>
          <span>Unable to render the Vega specification:</span>
          <span>{error}</span>
        </Message>
      )}
      <Container ref={containerRef} $height={height} $width={width} $hidden={!spec || !!error} />
      {blockedUrls.length > 0 && !error && (
        <BlockedUrlsNotice>Blocked URLs which are not in the URL allowlist: {blockedUrls.join(', ')}</BlockedUrlsNotice>
      )}
    </Wrapper>
  );
}, 'vega');

VegaVisualization.displayName = 'VegaVisualization';

export default VegaVisualization;
