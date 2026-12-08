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

import { ModalSubmit, FormField } from 'components/common';
import useLogin from 'components/login/useLogin';

type Props = {
  onErrorChange: (message?: string) => void;
};

const LoginForm = ({ onErrorChange }: Props) => {
  const { login, isLoading } = useLogin(onErrorChange);

  const onSignInClicked = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    onErrorChange();
    const formData = new FormData(event.currentTarget);
    const username = formData.get('username') as string;
    const password = formData.get('password') as string;
    const location = document.location.host;

    return login(username, password, location);
  };

  return (
    <form onSubmit={onSignInClicked}>
      <FormField id="username" type="text" label="Username" autoComplete="username" autoFocus required />

      <FormField id="password" type="password" label="Password" autoComplete="current-password" required />

      <ModalSubmit
        displayCancel={false}
        isSubmitting={isLoading}
        isAsyncSubmit
        submitLoadingText="Signing in..."
        submitButtonText="Sign in"
      />
    </form>
  );
};

export default LoginForm;
