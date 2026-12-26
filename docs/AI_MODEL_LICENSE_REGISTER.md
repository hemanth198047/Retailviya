# AI model and library licence register

The register itself is `ai-licences.json` (machine readable). Rules:

- Add a component there before the worker depends on it.
- Do not use models limited to non-commercial use (for example BRIA RMBG).
- Changing `OLLAMA_MODEL` means checking and recording that model's licence.
