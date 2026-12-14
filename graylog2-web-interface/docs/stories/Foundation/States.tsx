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
import styled, { css } from 'styled-components';

import { Button, Input } from 'components/bootstrap';
import StatCard from 'components/common/StatCard/StatCard';
import { HOVER_TRANSITION } from 'theme/constants';

import { Token } from './shared';
import SpecGrid, { SpecCard, SpecPreview } from './SpecGrid';

// ─── States ────────────────────────────────────────────────────────────────
// The shared interaction states. The colors are theme tokens (src/theme/sawmill/styled-components/utils),
// the hover timing is HOVER_TRANSITION (src/theme/constants.ts), and the field states are global styles
// (src/theme/GlobalThemeStyles.ts), so every component gets them without styling them itself.

const noop = () => {};

// The previews fill the card, like a field in a form. Input's own bottom margin is removed.
const Field = styled.div`
  width: 100%;

  .form-group {
    margin-bottom: 0;
  }
`;

const preview = (content: React.ReactNode, height = 110) => (
  <SpecPreview $centered $height={height}>
    <Field>{content}</Field>
  </SpecPreview>
);

// A field held in its focus state, so the page shows it without clicking.
const FocusedField = styled.input(
  ({ theme }) => css`
    &&& {
      border-color: ${theme.colors.input.borderFocus};
      box-shadow: ${theme.colors.input.boxShadow};
    }
  `,
);

// A field with an error, held in its focus state.
const FocusedErrorField = styled.input(
  ({ theme }) => css`
    &&& {
      border-color: ${theme.colors.input.borderError};
      box-shadow: ${theme.colors.input.boxShadowError};
    }
  `,
);

const HoverRow = styled.div(
  ({ theme }) => css`
    width: 100%;
    padding: ${theme.spacings.sm};
    border-radius: var(--mantine-radius-xxs);
    cursor: pointer;
    transition: background-color ${HOVER_TRANSITION};

    &:hover {
      background-color: ${theme.colors.table.row.backgroundHover};
    }
  `,
);

export const HoverSpec = () => (
  <SpecGrid minColumnWidth={220}>
    <SpecCard
      label={<Token>HOVER_TRANSITION</Token>}
      preview={preview(<Button bsStyle="primary">Hover me</Button>)}
      title="Buttons"
      meta="250ms ease">
      Filled buttons darken, light and outlined buttons get a stronger tint.
    </SpecCard>
    <SpecCard
      label={<Token>HOVER_TRANSITION</Token>}
      preview={preview(<StatCard label="Online" value={120} variant="success" onClick={noop} />, 150)}
      title="Cards"
      meta="input.borderFocus, input.boxShadow">
      Clickable cards show a blue outline and the 3px ring on hover and keyboard focus.
    </SpecCard>
    <SpecCard
      label={<Token>HOVER_TRANSITION</Token>}
      preview={preview(<HoverRow>Hover this row</HoverRow>)}
      title="Rows"
      meta="table.row.backgroundHover, 250ms ease">
      Table rows get a light gray background. Menu items use the hover background of a tertiary button.
    </SpecCard>
  </SpecGrid>
);

export const FocusSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      label={<Token>focus</Token>}
      preview={preview(
        <FocusedField className="form-control" defaultValue="Firewall logs" aria-label="Focused field" />,
      )}
      title="Focus"
      meta="input.borderFocus, input.boxShadow">
      The border turns the filled blue and a 3px ring in the same blue at 20% (40% in dark mode) appears outside it,
      without blur.
    </SpecCard>
    <SpecCard
      label={<Token>focus</Token>}
      preview={preview(<Input id="states-focus-live" type="text" label="Title" defaultValue="Firewall logs" />)}
      title="Try it">
      Click the field. Selects, the Select component, InputList and editable titles use the same focus style.
    </SpecCard>
  </SpecGrid>
);

export const DisabledSpec = () => (
  <SpecGrid minColumnWidth={220}>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(
        <Input id="states-disabled-field" type="text" label="Title" placeholder="e.g. Firewall logs" disabled />,
      )}
      title="Fields"
      meta="text.disabled, input.backgroundDisabled">
      The value and the placeholder use the disabled text color, on the disabled background.
    </SpecCard>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(<Button disabled>Save</Button>)}
      title="Buttons"
      meta="text.disabled, componentBackgrounds.filled.disabled">
      Every variant uses the same disabled text and background, without a hover state.
    </SpecCard>
    <SpecCard
      label={<Token>disabled</Token>}
      preview={preview(<Input id="states-disabled-checkbox" type="checkbox" label="Send notifications" disabled />)}
      title="Checkboxes and radios"
      meta="text.disabled">
      The label uses the disabled text color.
    </SpecCard>
  </SpecGrid>
);

export const ErrorSpec = () => (
  <SpecGrid minColumnWidth={240}>
    <SpecCard
      label={<Token>error</Token>}
      preview={preview(
        <Input id="states-error" type="text" label="Title" defaultValue="" error="Enter a title for the stream." />,
      )}
      title="Error"
      meta="input.borderError">
      The border and the message use one red. The label keeps its color.
    </SpecCard>
    <SpecCard
      label={<Token>error + focus</Token>}
      preview={preview(
        <FocusedErrorField className="form-control" defaultValue="" aria-label="Focused field with an error" />,
      )}
      title="Error with focus"
      meta="input.borderError, input.boxShadowError">
      The focus ring turns red too.
    </SpecCard>
  </SpecGrid>
);
