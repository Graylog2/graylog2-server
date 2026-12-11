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
import userEvent from '@testing-library/user-event';

import Accordion from './Accordion';
import AccordionItem from './AccordionItem';

describe('Accordion', () => {
  it('renders with all items closed', async () => {
    render(
      <Accordion id="accordion-test">
        <AccordionItem name="Example A">
          <h4>A as in Apple</h4>
        </AccordionItem>

        <AccordionItem name="Example 2">
          <h4>Two as in Teeth</h4>
        </AccordionItem>

        <AccordionItem name="Example III">
          <h4>Three as in Dimensions</h4>
        </AccordionItem>
      </Accordion>,
    );

    await screen.findByRole('button', { name: 'Example A', expanded: false });

    expect(screen.queryAllByRole('button', { expanded: true })).toHaveLength(0);
  });

  it('opens the item matching the active key, also when it is the item name', async () => {
    render(
      <Accordion id="accordion-test" activeKey="Example 2">
        <AccordionItem name="Example A">
          <h4>A as in Apple</h4>
        </AccordionItem>

        <AccordionItem name="Example 2">
          <h4>Two as in Teeth</h4>
        </AccordionItem>

        <AccordionItem name="Example III">
          <h4>Three as in Dimensions</h4>
        </AccordionItem>
      </Accordion>,
    );

    await screen.findByRole('button', { name: 'Example 2', expanded: true });

    expect(screen.queryAllByRole('button', { expanded: true })).toHaveLength(1);
  });

  it('calls onSelect with the item key', async () => {
    const onSelect = jest.fn();

    render(
      <Accordion id="accordion-test" activeKey="example-a" onSelect={onSelect}>
        <AccordionItem name="Example A">
          <h4>A as in Apple</h4>
        </AccordionItem>

        <AccordionItem name="Example 2">
          <h4>Two as in Teeth</h4>
        </AccordionItem>

        <AccordionItem name="Example III">
          <h4>Three as in Dimensions</h4>
        </AccordionItem>
      </Accordion>,
    );

    await userEvent.click(await screen.findByRole('button', { name: 'Example III' }));

    expect(onSelect).toHaveBeenCalledWith('example-iii');
  });
});
