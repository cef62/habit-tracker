import { defineConfig } from 'astro/config';

export default defineConfig({
  site: 'https://cef62.github.io',
  base: '/habit-tracker',
  // The default drops a line break after an inline tag, and with it the space between two words.
  compressHTML: true,
});
