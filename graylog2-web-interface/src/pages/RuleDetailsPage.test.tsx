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
import { render, screen } from 'wrappedTestingLibrary';

import { asMock } from 'helpers/mocking';
import useQuery from 'routing/useQuery';
import { useRule } from 'components/rules/hooks/useRules';
import type { RuleType } from 'components/rules/hooks/useRules';

import RuleDetailsPage from './RuleDetailsPage';

jest.mock('react-router-dom', () => ({
  ...jest.requireActual('react-router-dom'),
  useParams: () => ({ ruleId: 'rule-1' }),
}));
jest.mock('routing/useQuery');
jest.mock('components/rules/hooks/useRules', () => ({ useRule: jest.fn() }));
jest.mock('hooks/usePipelines', () => () => ({ data: [], isInitialLoading: false }));
jest.mock('components/rules/RuleContext', () => ({
  PipelineRulesProvider: ({ children }: React.PropsWithChildren) => children,
}));
jest.mock('components/rules/Rule', () => ({ isRuleBuilder }: { isRuleBuilder: boolean }) => (
  <div>{isRuleBuilder ? 'rule builder' : 'source code editor'}</div>
));

const rule = (ruleBuilder: RuleType['rule_builder'] | null) =>
  ({ id: 'rule-1', title: 'Rule', source: 'rule "Rule" when true then end', rule_builder: ruleBuilder }) as RuleType;

const mockRule = (ruleBuilder: RuleType['rule_builder'] | null) =>
  asMock(useRule).mockReturnValue({ data: rule(ruleBuilder), isInitialLoading: false, error: null } as ReturnType<
    typeof useRule
  >);

describe('RuleDetailsPage', () => {
  it('opens a rule builder rule in the rule builder, also without the rule_builder flag', async () => {
    asMock(useQuery).mockReturnValue({});
    mockRule({ operator: 'AND', conditions: [], actions: [] });

    render(<RuleDetailsPage />);

    await screen.findByText(/rule builder/i);
  });

  it('opens a rule without rule builder data in the source code editor, also with the rule_builder flag', async () => {
    asMock(useQuery).mockReturnValue({ rule_builder: 'true' });
    mockRule(null);

    render(<RuleDetailsPage />);

    await screen.findByText(/source code editor/i);
  });
});
