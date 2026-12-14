# Frontend Conventions

Coding conventions for the Graylog web interface. They apply to all changes, whether written by humans or AI agents.

## Code Style

- ESLint (`eslint-config-graylog`, based on [Airbnb](https://github.com/airbnb/javascript)) and Stylelint (`stylelint-config-graylog`) are authoritative.
- Fix visible ESLint warnings in files you touch.

## Naming

- Functions: verbs. Classes: nouns.
- React components: PascalCase file names (`MyComponent.tsx`).

## Components

- New components: TypeScript, functional, with hooks. Class components only for complex cases.
- When touching existing components, migrate them to typed functional components — except for trivial bugfixes where migration is riskier than the fix.
- Keep components under 300 lines.
- No business logic in components. Extract it into helper functions in nearby files, so it can be reused and tested.
- Don't add `useMemo`/`useCallback` only for performance — React Compiler handles it.

### Reusing Components

- Reuse shared components before creating new ones or using native HTML elements. Look at the [graylog-luma design system](https://graylog2.github.io/design-system) first (sources in `docs/stories/`), then `src/components/common` and `src/components/bootstrap`.
- `src/components/common`: shared components, including thin wrappers around Mantine components (`Stack`, `Text`, `Tooltip`, …). New shared components go here.
- `src/components/bootstrap`: replacements for former react-bootstrap components that keep their API (e.g. `Button` with `bsStyle`), today mostly built on Mantine. Only add a component here when it replaces a react-bootstrap one.
- The goal is a consistent UI the designer has approved, so avoid one-off UI in feature code. If a shared component is missing, create it in `src/components/common`, even while the design is still open, and document it with a story in `docs/stories/`. Without an approved design, say so in the story and the PR, and open a follow-up issue to align it with the designer.
- Patterns, recurring combinations of components such as entity list pages (`PageHeader` with a `CreateButton`, then a `PaginatedEntityTable`), follow `docs/stories/Patterns/` or, where a pattern isn't documented yet, the composition of existing pages of the same kind. Document a missing pattern in a separate PR. Check the Figma file or ask the designer first; if there is no design yet, start from what the code does and get the PR reviewed by frontend and design.

## Types

- Use TypeScript types for props, no PropTypes (dropped in React 19).
- Name the props type of a file's main component `Props` and place it directly above the component.
- For children, use `React.PropsWithChildren` instead of a `children` prop.
- Rely on type inference. Only add explicit types (including return types and callback types) when required or clearer.
  - Exception: exported `react-query` hooks explicitly type their return value to the fields we use, not the full `useQuery` result. This keeps the contract clear and tests easy to mock.
- Type all function arguments, no implicit `any`.
- Don't use `as unknown as <...>` to bypass type-checking.
- Unused parameters: `_` plus a meaningful name (`_eventType`, not `_`). See [discussion](https://github.com/Graylog2/graylog2-server/pull/12176#pullrequestreview-940555887).
- `types.d.ts` can hide errors like missing imports — temporarily rename it to `types.ts` to reveal them.

## Imports

- Single export: default export. Multiple exports: default export only for the module's main purpose.
- Use `index.ts` barrel files with caution — they can cause cyclic dependencies.

## State and Data

- State, in order of preference: `useState` (local) → `useContext` (shared in a hierarchy) → Redux (complex).
- No Reflux in new code. Replace existing stores with `react-query` or `useState`/`useContext` where possible; otherwise access them via `useStore`.
- Server state: `@tanstack/react-query`, wrapped in dedicated hooks instead of calling `useQuery`/`useMutation` in many components.
- API calls: typed stubs from `@graylog/server-api` and `@graylog/enterprise-api`. They are generated into `target/api` from the Swagger definition of the Maven build (`yarn generate:apidefs`) and not committed. Don't edit them. If a stub is still missing after regenerating, the backend API has to change first.
- Feature flags: read them with `useFeature('flag_name')`. Flags are defined and enabled by the backend, the frontend can't add one alone.
- Forms: `formik`, reusing existing Formik-based helpers and components. Before building or changing a form, read the Forms pattern (`docs/stories/Patterns/Forms.mdx` and `Forms.stories.tsx`) and follow it, see "Forms" under UI Styling.
- Session: every `fetch` from `FetchProvider` extends the user's session. Periodic requests must not — use `fetchPeriodically`, or pass `{ requestShouldExtendSession: false }` as the last argument of generated stubs.

## Testing

- Jest + [Testing Library](https://testing-library.com/). Test behavior from the user's perspective, not implementation details.
- One feature test per feature (e.g. an entity data table) covering its components and hooks. Add a separate unit test only for logic the feature test can't reach.
- Check existing tests first. Adjust them when behavior changes; add tests for important missing scenarios and for changed features without useful coverage.
- No snapshot tests for component state — use queries like `getByText`. Snapshots are fine for complex function return values.
- Import `render` from `wrappedTestingLibrary` (or `wrappedTestingLibrary/hooks`). Don't re-add providers it already includes (e.g. `DefaultQueryClientProvider`) unless you need an override.
- Choose queries by Testing Library's [priority guide](https://testing-library.com/docs/queries/about#priority).
- Use `findBy` for UI that may update asynchronously, and `await screen.findBy…` on its own — it already fails if the element is missing, no `expect(…).toBeInTheDocument()` needed.
- Don't mock `@tanstack/react-query`; mock the hook on top of it. If that hook lives inside a component, move it to its own file.
- Use `asMock(foo)`, never `foo as jest.Mock`. Mock Reflux stores with `MockStore` (both from `helpers/mocking`).
- For `react-select` inputs, use `helpers/selectEvent`.
- `console.warn` and `console.error` fail tests. Fix the cause; wrap only expected errors in `helpers/suppressConsole`.
- Reuse existing fixtures (shared ones in `test/fixtures/`, imported as `fixtures/...`) instead of large inline mocks. If none fits, create a fixture file following the local pattern, otherwise in a nearby `__tests__/` directory.
- Placement: `ComponentA.test.tsx` next to `ComponentA.tsx`. With fixtures: `__tests__/ComponentA.test.tsx` and `__tests__/ComponentA.test.case1.json`.

## JavaScript

- Use `??` instead of `||` for defaults. `||` also replaces `0`, `''` and `false`.
- Default parameters and destructuring defaults only apply to `undefined`, not `null`.
- Build objects with `Object.fromEntries`, not `Array.reduce`, which is slow for large arrays ([details](https://github.com/Graylog2/graylog2-server/pull/12162)).
- Dates: use `util/DateTime` and helpers like `useUserDateTime`, not `moment` directly. Extend `util/DateTime` if something is missing, to ease a future migration away from `moment`.

## Plugin System

- Register: `PluginStore.register(new PluginManifest({}, { key: [data] }));`. Consume: `usePluginEntities('key')`.
- Plugin store keys are not documented centrally — search the codebase.
- To combine plugin bindings (`PluginExports` objects), you **must** use `mergePluginBindings` from `util/mergePluginBindings`. `lodash/merge`, `Immutable.Map().mergeWith`, object spreads or manual concatenation overwrite or index-merge array-valued keys (e.g. `pageNavigation`, `routes`) and silently drop entries.

## Browser Compatibility

- Target the browsers in `supportedBrowsers.js`. Don't add workarounds for older, unsupported browsers.

## UI Styling

The [graylog-luma design system](https://graylog2.github.io/design-system) (sources in `docs/stories/`) documents further conventions, especially in **Foundation** and **Patterns**: tokens, form layout, entity-creation flows, writing rules. Guidance also lives in `.tsx` and `.stories.tsx` files, not just `.mdx`.

- Use `styled-components` with theme tokens instead of hard-coded values: `theme.spacings`, `theme.colors`, `theme.fonts.family`, `theme.fonts.size`.
- Style a component by wrapping it with `styled(...)`, not via selectors from a parent.
- All features must work on large and medium screens. On mobile, graphs and complex layouts may be limited.
- Use `Spinner` while loading data from the backend.
- Modals close on ESC. Form modals don't close on outside click (prevents data loss) and autofocus the first input.

### Forms

**Required reading:** every form follows the [Forms pattern](https://graylog2.github.io/design-system/?path=/docs/patterns-forms--docs) (`docs/stories/Patterns/Forms.mdx`, example in `Forms.stories.tsx`) for layout, required inputs and validation. Read it before building or changing a form, and check forms against it in reviews.

Forms that create an entity also follow the [Creating an Entity pattern](https://graylog2.github.io/design-system/?path=/docs/patterns-creating-an-entity--docs) (`docs/stories/Patterns/CreatingAnEntity.mdx`).

### Buttons

- Button styles (`bsStyle`), see the Button page of the design system for the filled, light and outlined variants:

| Style     | Color | Use for                                                 |
| --------- | ----- | ------------------------------------------------------- |
| `default` | Gray  | Most actions (the default)                              |
| `primary` | Blue  | The most important action of a view, e.g. creating data |
| `danger`  | Red   | Destructive or potentially dangerous actions            |

- No `link` style buttons — use anchors for navigation.
- Table columns: Right-align numbers, left-align everything else (e.g. strings, dates, statuses, labels like `High`), and align headers with their cells.
  See `docs/stories/Patterns/Tables.mdx`.

## Theme

The theme lives in `src/theme/sawmill`. `THEME_BASE.ts` defines the color shade matrix, which the Mantine theme is built on. `styled-components/utils/colors.ts` maps these shades to the tokens of the styled-components theme (`theme.colors.*`), which match the tokens in Figma.

- Only our designer changes the color shade matrix in `THEME_BASE.ts`. To change the color of an element or token, point the token to a different shade instead.
- Reuse existing tokens where they fit. Tokens named after their purpose, like `theme.colors.input.borderFocus`, are only used for that purpose.
- Prefer descriptive tokens like `theme.colors.section.filled.background` over generic helpers like `theme.colors.variant.lighter.danger` or `theme.colors.gray[60]`. Descriptive tokens can use different shades in light and dark mode.
- New tokens need a name that describes their usage. Inform the designer when you add one. Add them to `styled-components/utils/colors.ts` and their type to `styled-components/types.ts`. Applying an opacity with `opacify` is fine.
- The default themes are read from the generated `mantine/generated/theme.json` and `styled-components/generated/theme.json`. After changing `THEME_BASE.ts` or the color utils, run `yarn generate:themes` and commit the generated files. Custom themes from the customization page are generated at runtime.

## Refactoring

- Put refactoring in separate commits, and in a separate PR if it grows large.
- Near releases or for backports, defer refactoring that adds too much risk.
