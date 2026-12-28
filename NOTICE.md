# Third-party code

This project is under the GNU General Public License version 3 (see `LICENSE`). It builds on:

- **MockBukkit** (MIT), https://github.com/MockBukkit/MockBukkit : `shim/base.patch` changes its commit `cb66132`.
- **Paper API / Bukkit** (GPL-3.0), https://github.com/PaperMC/Paper : files of `shim/patched/` are modified versions.
- **Pumpkin plugin interface** (MIT or Apache-2.0), https://github.com/Pumpkin-MC/Pumpkin : `crates/bridge/wit/`.

Classes under `net.minecraft`, `com.mojang` or the package of a plugin are our own implementations. They only carry the names plugins look
for. This repository holds no Minecraft code, no plugin file and no translated plugin.

Minecraft is a trademark of Mojang Synergies AB. This project is not approved by or associated with Mojang, Microsoft, PaperMC or the
Pumpkin project.

## MockBukkit license

MIT License

Copyright (c) 2017 Sebastiaan de Schaetzen

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
