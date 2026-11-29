import { Combobox, createTheme } from '@mantine/core';

export const editorTheme = createTheme({
  primaryColor: 'cyan',
  defaultRadius: 'sm',
  fontFamily: "'Space Grotesk', system-ui, sans-serif",
  fontFamilyMonospace: "'JetBrains Mono', ui-monospace, 'Courier New', monospace",
  headings: { fontFamily: "'Space Grotesk', system-ui, sans-serif" },
  components: {
    Combobox: Combobox.extend({ defaultProps: { keepMounted: false } }),
  },
});
