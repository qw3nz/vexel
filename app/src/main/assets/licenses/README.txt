Liquid glass: the lens (refraction) and highlight shaders in render/LiquidGlass.kt and data/LiquidMath.kt
are adapted from AndroidLiquidGlass (Backdrop) by Kyant, Apache License 2.0
(https://github.com/Kyant0/AndroidLiquidGlass). Changes: one combined shader, rotation support, a node-based
shape (rounded rectangle) and a CPU copy of the same math for PNG export. License text: AndroidLiquidGlass-LICENSE.txt

Glass parameters (blur, lens height and amount, saturation, tint, highlight) and the press-stretch formula are adapted from
Compose-HIG (github.com/ienground/compose-hig) by ienground, Apache License 2.0, which in turn uses Kyant's Backdrop library.
