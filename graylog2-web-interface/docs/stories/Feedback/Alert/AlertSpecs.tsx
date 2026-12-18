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
import styled from 'styled-components';

import { Alert } from 'components/bootstrap';

import { Token } from '../../Foundation/shared';
import SpecGrid, { SpecCard, SpecPreview } from '../../Foundation/SpecGrid';

// Spec grids of the Alert page, see Foundation/SpecGrid.tsx.

const noop = () => {};

// The previews fill the card. The alert's own vertical margin is removed.
const Field = styled.div`
  width: 100%;

  .mantine-Alert-root {
    margin: 0;
  }
`;

const preview = (alert: React.ReactNode) => (
  <SpecPreview $centered $height={130}>
    <Field>{alert}</Field>
  </SpecPreview>
);

export const AlertVariantsSpec = () => (
  <SpecGrid minColumnWidth={260}>
    <SpecCard
      label={<Token>info</Token>}
      preview={preview(<Alert bsStyle="info">Changes apply to new messages only.</Alert>)}
      title="Info"
      meta="secondary.lightCyan, textAccents.cyan, info icon">
      Neutral information that helps users understand the page or a result.
    </SpecCard>
    <SpecCard
      label={<Token>success</Token>}
      preview={preview(<Alert bsStyle="success">The stream was started.</Alert>)}
      title="Success"
      meta="secondary.green, textAccents.green, check_circle icon">
      Confirms that something worked. For short confirmations after an action, prefer a toast.
    </SpecCard>
    <SpecCard
      label={<Token>warning</Token>}
      preview={preview(<Alert bsStyle="warning">The index set is almost full.</Alert>)}
      title="Warning"
      meta="secondary.yellow, textAccents.yellow, warning icon">
      Something may cause a problem later, or needs attention before users continue.
    </SpecCard>
    <SpecCard
      label={<Token>danger</Token>}
      preview={preview(<Alert bsStyle="danger">The input couldn&apos;t be started. Check the port.</Alert>)}
      title="Danger"
      meta="secondary.red, textAccents.red, error icon">
      An error or a failure. Say what went wrong and what users can do about it.
    </SpecCard>
    <SpecCard
      label={<Token>default</Token>}
      preview={preview(<Alert>No messages match the current search.</Alert>)}
      title="Default"
      meta="secondary.gray, textAccents.gray, info icon">
      A neutral note without a status. Rarely used, prefer info.
    </SpecCard>
  </SpecGrid>
);

export const AlertPartsSpec = () => (
  <SpecGrid minColumnWidth={260}>
    <SpecCard
      label={<Token>title</Token>}
      preview={preview(
        <Alert bsStyle="warning" title="Index set almost full">
          Rotate or delete indices to free up space.
        </Alert>,
      )}
      title="Title">
      A short summary in bold above the message, for alerts with more than one sentence.
    </SpecCard>
    <SpecCard
      label={<Token>onDismiss</Token>}
      preview={preview(
        <Alert bsStyle="info" onDismiss={noop}>
          You can now pin columns.
        </Alert>,
      )}
      title="Dismissible">
      Adds a close button. Only for alerts that users can safely hide.
    </SpecCard>
    <SpecCard
      label={<Token>noIcon</Token>}
      preview={preview(
        <Alert bsStyle="info" noIcon>
          Changes apply to new messages only.
        </Alert>,
      )}
      title="Without icon">
      Hides the icon, e.g. when space is tight. The color then carries the status, so keep the text clear.
    </SpecCard>
    <SpecCard
      label={<Token>compact</Token>}
      preview={preview(
        <Alert bsStyle="info" compact>
          Changes apply to new messages only.
        </Alert>,
      )}
      title="Compact">
      Less padding, for alerts inside forms, cards or tables.
    </SpecCard>
  </SpecGrid>
);
