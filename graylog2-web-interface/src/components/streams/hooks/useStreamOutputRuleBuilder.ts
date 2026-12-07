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
import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { StreamDestinationsFiltersBuilder } from '@graylog/server-api';

import type {
  BlockDict,
  BlockFieldDict,
  RuleBlock,
  RuleBuilderType,
  RuleBuilderTypeName,
} from 'components/rules/rule-builder/types';
import { RuleBuilderTypes } from 'components/rules/rule-builder/types';
import type { StreamOutputFilterRule } from 'components/streams/StreamDetails/output-filter/Types';
import { defaultOnError } from 'util/conditional/onError';

type FunctionDescriptor = Awaited<
  ReturnType<typeof StreamDestinationsFiltersBuilder.getConditions>
>['conditions'][number];
type ParameterDescriptor = FunctionDescriptor['params'][number];
type ValidatedRuleBuilder = Awaited<
  ReturnType<typeof StreamDestinationsFiltersBuilder.validateRule>
>['rule_builder']['rule_builder'];
type RuleBuilderStep = ValidatedRuleBuilder['conditions'][number];

const isRuleBuilderTypeName = (type: string): type is RuleBuilderTypeName =>
  Object.values(RuleBuilderTypes).some((knownType) => knownType === type);

// Stream filters only offer core conditions, which use core types.
const toRuleBuilderTypeName = (type: string) => (isRuleBuilderTypeName(type) ? type : RuleBuilderTypes.Object);

// The generated types mark fields as optional which the rule builder types require.
const toBlockFieldDict = (param: ParameterDescriptor): BlockFieldDict => ({
  ...param,
  type: toRuleBuilderTypeName(param.type),
  transformed_type: toRuleBuilderTypeName(param.transformed_type),
  description: param.description,
});

const toBlockDict = (descriptor: FunctionDescriptor): BlockDict => ({
  ...descriptor,
  return_type: toRuleBuilderTypeName(descriptor.return_type),
  deprecated: descriptor.deprecated,
  description: descriptor.description,
  params: descriptor.params?.map(toBlockFieldDict),
  rule_builder_name: descriptor.rule_builder_name,
  rule_builder_title: descriptor.rule_builder_title,
});

const toRuleBlock = (step: RuleBuilderStep): RuleBlock => ({
  ...step,
  function: step.function,
  id: step.id,
  params: step.params,
});

const toRuleBuilder = (ruleBuilder: ValidatedRuleBuilder): RuleBuilderType => ({
  ...ruleBuilder,
  conditions: ruleBuilder.conditions?.map(toRuleBlock),
  actions: ruleBuilder.actions?.map(toRuleBlock),
});

const fetchRuleConditions = async () =>
  StreamDestinationsFiltersBuilder.getConditions().then((resp) => resp.conditions.map(toBlockDict));

export const fetchValidateRule = async (currentRule: StreamOutputFilterRule): Promise<StreamOutputFilterRule> => {
  // eslint-disable-next-line @typescript-eslint/no-unused-vars
  const { stream_id, destination_type, status, source, rule: rule_builder, ...ruleToValidate }: any = currentRule;

  return StreamDestinationsFiltersBuilder.validateRule({ rule_builder, ...ruleToValidate }).then((resp) => {
    const {
      rule_builder: { rule_builder: rule, ...validRule },
    } = resp;

    return { ...currentRule, rule: toRuleBuilder(rule), ...validRule };
  });
};

const useStreamOutputRuleBuilder = () => {
  const {
    data: conditions,
    refetch: refetchConditions,
    isFetching: isLoadingConditions,
  } = useQuery({
    queryKey: ['stream', 'filter', 'conditions'],

    queryFn: () =>
      defaultOnError(
        fetchRuleConditions(),
        'Loading Stream Output Filter Rule Builder Conditions list failed with status',
        'Could not load Stream Output Filter Rule Builder Conditions list.',
      ),

    placeholderData: keepPreviousData,
  });

  return {
    conditions: conditions,
    refetchConditions,
    isLoadingConditions,
  };
};

export default useStreamOutputRuleBuilder;
