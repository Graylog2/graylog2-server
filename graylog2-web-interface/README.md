# Graylog Web Interface

## Requirements
- [Node.js](https://nodejs.org/)
- [Yarn](https://yarnpkg.com/). The version used by the project is checked in, any installed `yarn` command (1.22 or newer) will pick it up.

**Note:** Use Yarn (v1), not npm.

## Development Setup

* Install the requirements listed above
* Run `yarn install`
* Run `yarn start` to build the project for development and start the development server. You can exclude any Graylog frontend plugins from the build by running `disable_plugins=true yarn start` instead
* Open http://localhost:8080 in your browser to access the Graylog web interface

The `yarn start` (or `disable_plugins=true yarn start`) command runs the webpack dev server (`webpack serve`), which rebuilds when you save a file.

### Run development server in a different host and port

You can start the development server in any other host and port that you like:

- Use the `--host=<hostname>` option to change the default host the development server uses. The default host is `127.0.0.1`
- Use the `--port=<port>` option to change the default port number the development server uses. The default value is `8080`. The server will pick a random port if the port you try to use is already in use

E.g. `yarn start --host=0.0.0.0 --port=8000` will start the development server in all available network interfaces using the port 8000.

## Contributing

Please have a look at the [CONTRIBUTING.md](CONTRIBUTING.md) for how to contribute, and at [CONVENTIONS.md](CONVENTIONS.md) for our coding conventions and best practices.

## Design system
The [graylog-luma design system](https://graylog2.github.io/design-system) documents our shared components, foundations and UI patterns. Its sources live in `docs/`.

To run it locally, install the web interface's dependencies first (see [Development Setup](#development-setup)). Then run `yarn install` and `yarn storybook` in `docs/`. Storybook opens on http://localhost:6006.

## Configure your editor

We mainly develop using IntelliJ or WebStorm. If you also decide to use them to work in Graylog, enable `React JSX` as Javascript language version to support the JSX language extension. This setting was called `JSX harmony` before, and it is available in one or the other form since IntelliJ 14 and WebStorm 9.

## Update Javascript dependencies

1. Update a single dependency

    * Run `yarn up <package>@<version>`
    * Commit any changes in both `package.json` and `yarn.lock` files
    * Do any changes required to adapt the code to the upgraded modules

1. Update many dependencies

    * It may be dangerous updating many dependencies at the same time, so be sure you checked the upgrade notes of all modules before getting started. Once you are ready to upgrade the modules, Yarn provides a few options to do it:
        * You can pass all packages you want to upgrade to Yarn: `yarn up <package1> <package2>...`
        * Yarn also supports upgrading packages matching a pattern, so you can execute `yarn up '<pattern>'`, e.g. `yarn up '@mantine/*'`
        * You could execute `yarn up '*'` if you really want to upgrade all packages
    * After doing the upgrade, remember to commit both the `package.json` and `yarn.lock` files
