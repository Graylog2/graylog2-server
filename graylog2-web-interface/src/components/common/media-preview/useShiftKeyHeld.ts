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

const useShiftKeyHeld = () => {
  const [held, setHeld] = useState(false);

  useEffect(() => {
    const update = (event: KeyboardEvent) => setHeld(event.shiftKey);
    // The key up is lost when the window loses focus while Shift is held.
    const release = () => setHeld(false);

    document.addEventListener('keydown', update);
    document.addEventListener('keyup', update);
    window.addEventListener('blur', release);

    return () => {
      document.removeEventListener('keydown', update);
      document.removeEventListener('keyup', update);
      window.removeEventListener('blur', release);
    };
  }, []);

  return held;
};

export default useShiftKeyHeld;
