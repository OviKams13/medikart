// Packages published as ES modules for React Native (the "react-native" export condition) must
// be transformed by Babel: the preset only does it for react-native and @react-native packages.
const transformedPackages = [
  '(jest-)?react-native',
  '@react-native(-community|-firebase|-google-signin)?',
  '@react-navigation',
  '@reduxjs/toolkit',
  '@tanstack',
  'react-redux',
  'redux',
  'redux-thunk',
  'immer',
  'reselect',
];

module.exports = {
  preset: '@react-native/jest-preset',
  setupFiles: [
    '<rootDir>/jest.setup.js',
    // 5.1: mock of the Google Sign-In native module, shipped by the library (path from its docs;
    // not in its package "exports", so it is reached through the hoisted node_modules folder).
    '<rootDir>/../../node_modules/@react-native-google-signin/google-signin/jest/build/jest/setup.js',
  ],
  transformIgnorePatterns: [`node_modules/(?!(${transformedPackages.join('|')})/)`],
};
