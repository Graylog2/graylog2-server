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
import { useEffect, useState } from 'react';
import type { RefObject } from 'react';

const normalize = (text: string | null | undefined) => {
  const normalized = text?.replace(/\s+/g, ' ').trim();

  return normalized ? normalized : undefined;
};

// The visible text of an element, following changes, e.g. once content loaded.
const useElementText = (ref: RefObject<HTMLElement | null>) => {
  const [text, setText] = useState<string | undefined>();

  useEffect(() => {
    const element = ref.current;

    if (!element) {
      return undefined;
    }

    const update = () => setText(normalize(element.textContent));
    update();

    const observer = new MutationObserver(update);
    observer.observe(element, { childList: true, subtree: true, characterData: true });

    return () => observer.disconnect();
  }, [ref]);

  return text;
};

export default useElementText;
