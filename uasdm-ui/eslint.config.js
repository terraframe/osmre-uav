/*
 *
 */
// @ts-check
const eslint = require("@eslint/js");
const { defineConfig } = require("eslint/config");
const tseslint = require("typescript-eslint");
const angular = require("angular-eslint");

/**
 * Rules that flag existing, working code (style, modernization, typing
 * strictness, accessibility). They report as warnings so `npm run lint`
 * stays usable while the backlog is worked down; promote a rule back to
 * "error" once its warnings are fixed.
 */
const backlogTsRules = {
  "@angular-eslint/prefer-inject": "warn",
  "@angular-eslint/no-empty-lifecycle-method": "warn",
  "@angular-eslint/no-output-on-prefix": "warn",
  "@angular-eslint/no-output-native": "warn",
  "@angular-eslint/no-input-rename": "warn",
  "@typescript-eslint/no-explicit-any": "warn",
  "@typescript-eslint/no-unused-vars": "warn",
  "@typescript-eslint/no-inferrable-types": "warn",
  "@typescript-eslint/no-empty-function": "warn",
  "@typescript-eslint/no-empty-object-type": "warn",
  "@typescript-eslint/no-wrapper-object-types": "warn",
  "@typescript-eslint/no-unsafe-function-type": "warn",
  "@typescript-eslint/no-this-alias": "warn",
  "@typescript-eslint/ban-ts-comment": "warn",
  "@typescript-eslint/consistent-type-assertions": "warn",
  "@typescript-eslint/consistent-type-definitions": "warn",
  "@typescript-eslint/consistent-indexed-object-style": "warn",
  "@typescript-eslint/consistent-generic-constructors": "warn",
  "@typescript-eslint/prefer-for-of": "warn",
  "prefer-const": "warn",
  "no-var": "warn",
};

const backlogTemplateRules = {
  "@angular-eslint/template/eqeqeq": "warn",
  "@angular-eslint/template/label-has-associated-control": "warn",
  "@angular-eslint/template/click-events-have-key-events": "warn",
  "@angular-eslint/template/interactive-supports-focus": "warn",
  "@angular-eslint/template/alt-text": "warn",
  "@angular-eslint/template/elements-content": "warn",
  "@angular-eslint/template/no-autofocus": "warn",
};

module.exports = defineConfig([
  {
    files: ["**/*.ts"],
    extends: [
      eslint.configs.recommended,
      tseslint.configs.recommended,
      tseslint.configs.stylistic,
      angular.configs.tsRecommended,
    ],
    processor: angular.processInlineTemplates,
    rules: {
      // Selectors in this app are unprefixed (e.g. generic-table, loading-bar).
      "@angular-eslint/directive-selector": "off",
      "@angular-eslint/component-selector": "off",
      ...backlogTsRules,
    },
  },
  {
    files: ["**/*.html"],
    extends: [
      angular.configs.templateRecommended,
      angular.configs.templateAccessibility,
    ],
    rules: {
      ...backlogTemplateRules,
    },
  },
]);
