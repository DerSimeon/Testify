# Security Policy

## Supported Versions

Security fixes are provided for the latest stable Testify release.

## Reporting A Vulnerability

Please report security issues privately: open the [Security tab](https://github.com/DerSimeon/Testify/security) and choose "Report a vulnerability".

Do not open a public issue for vulnerabilities involving helper-plugin transport, artifact handling, server process startup, or credential exposure.

## Helper Plugin Boundary

The helper plugin control channel is intended for local, managed test servers only. It binds to loopback and requires a per-test token written inside the managed server work directory.
