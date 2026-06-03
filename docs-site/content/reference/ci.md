# CI Setup

Run normal checks on every pull request:

```bash
./gradlew check
```

Run real managed-server tests manually or on a schedule:

```bash
./gradlew -Ptestify.realTests=true test
```

Pin `serverJar` or `serverBuild` for fully reproducible CI. Letting Testify download `latest` is best for local exploration and smoke tests.
