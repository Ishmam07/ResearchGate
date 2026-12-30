/** PostCSS plugin: raises small pixel font sizes across every stylesheet, leaving headings as they are. */
const bigger = (px) => (px <= 10 ? 12 : px <= 13 ? px + 1.5 : px <= 15 ? px + 1 : px);

export default function fontScale() {
  return {
    postcssPlugin: 'rg-font-scale',
    Declaration(declaration) {
      if (declaration.prop !== 'font-size' && declaration.prop !== 'font') return;
      if (declaration.source?.input.file?.includes('node_modules')) return;
      if (declaration.rgScaled) return;
      declaration.rgScaled = true;
      // In the `font` shorthand only the first pixel value is the size.
      declaration.value = declaration.value.replace(/(^|\s)(\d*\.?\d+)px/, (_, space, px) => `${space}${bigger(Number(px))}px`);
    },
  };
}
fontScale.postcss = true;
