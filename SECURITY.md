# Security Best Practices

## API Key Management ✅

### Current Implementation

API keys are **never** stored in source code. Instead:

1. **local.properties** - Gitignored file for local development
   - Contains: `GEMINI_API_KEY=your_key_here`
   - Never committed to Git
   - Each developer maintains their own

2. **BuildConfig** - Compile-time configuration
   - API key injected during build from local.properties
   - Accessible via `BuildConfig.GEMINI_API_KEY`
   - Type-safe access with validation

### Setup

```bash
# 1. Copy template
cp local.properties.template local.properties

# 2. Add your API key
echo "GEMINI_API_KEY=AIzaSy..." >> local.properties

# 3. Verify it's gitignored
git check-ignore local.properties
# Should output: local.properties
```

### How It Works

```kotlin
// build.gradle.kts reads from local.properties
val properties = Properties()
properties.load(rootProject.file("local.properties").inputStream())

buildConfigField(
    "String",
    "GEMINI_API_KEY",
    "\"${properties.getProperty("GEMINI_API_KEY", "")}\""
)
```

```kotlin
// GeminiConfig.kt accesses it safely
val API_KEY: String
    get() = BuildConfig.GEMINI_API_KEY.ifEmpty {
        throw IllegalStateException("GEMINI_API_KEY not set")
    }
```

## What's Protected

✅ **Gemini API Key** - Never in source code
✅ **local.properties** - Gitignored
✅ **BuildConfig values** - Compile-time only

## What's NOT Protected (Yet)

⚠️ **Decompilation** - API key can be extracted from APK
- Mitigation: Use ProGuard obfuscation in release builds
- Future: Server-side proxy for API calls

⚠️ **Memory dumps** - Key visible in runtime memory
- Mitigation: Clear sensitive data after use
- Future: Use Android Keystore for encryption

⚠️ **Logging** - Avoid logging API keys
- Current: No API key logging in codebase
- TODO: Add lint rules to prevent accidental logging

## Production Recommendations

### Phase 1: Current (Development)
- ✅ local.properties for API keys
- ✅ Gitignore sensitive files
- ✅ BuildConfig for compile-time injection

### Phase 2: Testing (Beta)
- 🔄 ProGuard obfuscation
- 🔄 Certificate pinning for API calls
- 🔄 Root detection

### Phase 3: Production (Release)
- ❌ Server-side API proxy
- ❌ API key rotation mechanism
- ❌ Rate limiting and monitoring
- ❌ Android Keystore for secrets

## CI/CD Security

For continuous integration:

```yaml
# GitHub Actions example
- name: Create local.properties
  run: |
    echo "GEMINI_API_KEY=${{ secrets.GEMINI_API_KEY }}" > local.properties
```

Store API keys in:
- GitHub Secrets
- GitLab CI/CD Variables
- Jenkins Credentials
- **Never** in repository files

## Audit Checklist

- [x] API keys not in source code
- [x] local.properties gitignored
- [x] Template file for developers
- [x] Validation on missing keys
- [ ] ProGuard rules for obfuscation
- [ ] Certificate pinning
- [ ] Root detection
- [ ] Server-side proxy

## Reporting Security Issues

If you find a security vulnerability:
1. **Do NOT** open a public issue
2. Email security concerns privately
3. Allow time for fix before disclosure

---

**Last Updated:** 2026-02-09
**Security Level:** Development (Not production-ready)
