# تراخيص توليد الصوت

التسجيلات الأمريكية تُولَّد على GitHub Actions بنموذج [Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) (Apache 2.0)، صوتا `af_heart` و`am_michael`.
التطبيق يحمل ملفات الصوت الناتجة فقط؛ لا يحمل النموذج ولا أي مكتبة من الجدول.

ملاحظات:
- `phonemizer-fork` (GPL) و`espeakng-loader` (الترخيص غير مذكور في بياناته، وهو يغلّف espeak-ng المرخّص GPL) يُثبَّتان تبعاً لمكتبة misaki على خادم البناء. احتياطي espeak معطَّل في `tools/generate_audio.py` فلا يشارك في نطق أي كلمة، ولا يُوزَّع أي منهما مع التطبيق.
- `num2words` (LGPL) يُستخدم وقت التوليد فقط.
- بحسب بطاقة النموذج، جزء من بيانات تدريبه صوت اصطناعي من محركات تجارية مغلقة.

## الحزم المثبّتة وقت التوليد (تقرير pip-licenses، 2026-12-23)

| الحزمة | الإصدار | الترخيص |
|---|---|---|
| transformers | 5.27.1 | Apache 2.0 License |
| csvw | 4.2.0 | Apache 2.0; Apache Software License |
| rfc3986 | 1.5.0 | Apache 2.0; Apache Software License |
| segments | 2.4.0 | Apache 2.0; Apache Software License |
| kokoro | 0.9.4 | Apache License |
| misaki | 0.9.4 | Apache License |
| safetensors | 0.8.0 | Apache Software License |
| tokenizers | 0.23.3 | Apache Software License |
| huggingface_hub | 2.8.0 | Apache Software License; Apache-2.0 |
| requests | 2.34.2 | Apache Software License; Apache-2.0 |
| hf-xet | 1.8.2 | Apache-2.0 |
| kernels | 0.19.3 | Apache-2.0 |
| tzdata | 2026.6 | Apache-2.0 |
| regex | 2026.12.19 | Apache-2.0 AND CNRI-Python |
| packaging | 26.4 | Apache-2.0 OR BSD-2-Clause |
| soundfile | 0.14.0 | BSD 3-Clause License; BSD License |
| uritemplate | 4.2.0 | BSD 3-Clause OR Apache-2.0 |
| Jinja2 | 3.1.6 | BSD License |
| rdflib | 7.6.0 | BSD License; BSD-3-Clause |
| torch | 2.8.0+cpu | BSD License; BSD-3-Clause |
| isodate | 0.7.2 | BSD License |
| Pygments | 2.21.1 | BSD-2-Clause |
| wrapt | 2.5.2 | BSD-2-Clause |
| MarkupSafe | 3.0.3 | BSD-3-Clause |
| babel | 2.19.0 | BSD-3-Clause |
| click | 8.5.1 | BSD-3-Clause |
| cloudpickle | 3.1.3 | BSD-3-Clause |
| fsspec | 2026.9.0 | BSD-3-Clause |
| httpcore2 | 2.18.1 | BSD-3-Clause |
| httpx2 | 2.18.1 | BSD-3-Clause |
| idna | 3.22 | BSD-3-Clause |
| joblib | 1.6.0 | BSD-3-Clause |
| networkx | 3.7 | BSD-3-Clause |
| pycparser | 3.12 | BSD-3-Clause |
| python-dateutil | 4.0.0 | BSD-3-Clause |
| numpy | 2.5.5 | BSD-3-Clause AND 0BSD AND MIT AND Zlib AND CC0-1.0 |
| blis | 1.3.4 | BSD; BSD License |
| mpmath | 1.3.0 | BSD; BSD License |
| sympy | 1.14.0 | BSD; BSD License |
| phonemizer-fork | 3.3.2 | GNU GENERAL PUBLIC LICENSE |
| num2words | 0.5.14 | GNU Library or Lesser General Public License (LGPL); LGPL |
| shellingham | 1.5.4 | ISC License; ISC License (ISCL) |
| annotated-doc | 0.0.7 | MIT |
| annotated-types | 0.8.0 | MIT |
| anyio | 4.16.0 | MIT |
| attrs | 26.1.0 | MIT |
| charset-normalizer | 3.5.3 | MIT |
| curated-transformers | 0.1.1 | MIT |
| dlinfo | 2.0.0 | MIT |
| en_core_web_sm | 3.8.0 | MIT |
| filelock | 4.6.1 | MIT |
| jsonschema | 4.26.0 | MIT |
| jsonschema-specifications | 2025.9.1 | MIT |
| language-tags | 1.3.2 | MIT |
| pydantic | 2.14.4 | MIT |
| pydantic_core | 2.50.5 | MIT |
| pyparsing | 3.3.4 | MIT |
| referencing | 0.37.0 | MIT |
| rpds-py | 2026.9.1 | MIT |
| smart_open | 10.0.6 | MIT |
| spacy-curated-transformers | 0.3.1 | MIT |
| spacy-loggers | 1.0.5 | MIT |
| termcolor | 3.4.0 | MIT |
| tomlkit | 0.15.3 | MIT |
| truststore | 0.10.5 | MIT |
| typer | 0.29.5 | MIT |
| typing-inspection | 0.4.5 | MIT |
| urllib3 | 2.8.1 | MIT |
| wasabi | 1.1.3 | MIT |
| addict | 2.4.0 | MIT License |
| cloudpathlib | 0.26.0 | MIT License |
| loguru | 0.8.0 | MIT License |
| markdown-it-py | 4.4.0 | MIT License |
| mdurl | 0.1.2 | MIT License |
| setuptools | 78.1.0 | MIT License |
| cffi | 2.1.1 | MIT-0 |
| PyYAML | 6.0.5 | MIT; MIT License |
| catalogue | 2.0.10 | MIT; MIT License |
| confection | 1.3.4 | MIT; MIT License |
| curated-tokenizers | 0.0.10 | MIT; MIT License |
| cymem | 2.0.16 | MIT; MIT License |
| docopt | 0.6.2 | MIT; MIT License |
| h11 | 0.16.0 | MIT; MIT License |
| murmurhash | 1.0.16 | MIT; MIT License |
| preshed | 3.0.16 | MIT; MIT License |
| rich | 15.0.0 | MIT; MIT License |
| spacy | 3.8.21 | MIT; MIT License |
| spacy-legacy | 3.0.12 | MIT; MIT License |
| srsly | 2.5.6 | MIT; MIT License |
| thinc | 10.0.0 | MIT; MIT License |
| weasel | 1.1.0 | MIT; MIT License |
| tqdm | 4.70.2 | MPL-2.0 AND MIT |
| certifi | 2026.11.20 | MPL-2.0; Mozilla Public License 2.0 (MPL 2.0) |
| typing_extensions | 4.16.0 | PSF-2.0 |
| espeakng-loader | 0.2.4 | UNKNOWN |
