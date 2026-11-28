# ChessTier CI runner: GitHub Actions runner + JDK 21 + Android SDK + headless desktop deps.
# Versions mirror .github/workflows/tests.yml (Temurin 21, android-36, build-tools 36.0.0).
FROM ubuntu:24.04@sha256:fe81560990fae86dc4743202b2cb4d3df98d0bcf949173cecef15ce1127ef852

ARG DEBIAN_FRONTEND=noninteractive
ARG TEMURIN_VERSION=21.0.13.0.0+9-1
ARG ADOPTIUM_GPG_FPR=3B04D753C9050D9A5D343F39843C48A565F8F04B
ARG RUNNER_VERSION=2.338.2
ARG RUNNER_SHA256=baebf204307bac6193480852732f0aba2ae97b6c5597c244f4d5558390147c40
ARG CMDLINE_TOOLS_BUILD=11076708
ARG CMDLINE_TOOLS_SHA256=2d2d50857e4eb553af5a6dc3ad507a17adf43d115264b1afc116f95c92e5e258
ARG ANDROID_PLATFORM=android-36
ARG ANDROID_BUILD_TOOLS=36.0.0
# NDK + make compile o Stockfish enxuto (-PengineNetsOnDemand=true); mantenha igual ao NDK_VERSION de .github/actions/setup-ci.
ARG ANDROID_NDK=ndk;27.2.12479018
# Unraid owns appdata as nobody:users (99:100); matching it avoids chown surprises on the volumes.
ARG RUNNER_UID=99
ARG RUNNER_GID=100

# Base tools, headless rendering for Compose desktopTest (Skia: GL/EGL + fonts + X libs), python3 for the test summary step.
RUN apt-get update && apt-get install -y --no-install-recommends \
      ca-certificates curl wget gnupg git unzip zip jq tini python3 make libicu74 libssl3t64 \
      fontconfig fonts-dejavu-core fonts-liberation libfreetype6 \
      libgl1 libegl1 libglx-mesa0 libgl1-mesa-dri libglu1-mesa \
      libx11-6 libxext6 libxrender1 libxtst6 libxi6 libxrandr2 libxxf86vm1 \
      xvfb xauth \
    && fc-cache -f \
    && rm -rf /var/lib/apt/lists/*

# Temurin 21 (same distribution as actions/setup-java in tests.yml).
RUN curl -fsSL -o /tmp/adoptium.asc https://packages.adoptium.net/artifactory/api/gpg/key/public \
    && gpg --show-keys --with-colons /tmp/adoptium.asc | grep -q "^fpr:::::::::${ADOPTIUM_GPG_FPR}:" \
    && gpg --dearmor -o /usr/share/keyrings/adoptium.gpg /tmp/adoptium.asc && rm /tmp/adoptium.asc \
    && echo "deb [signed-by=/usr/share/keyrings/adoptium.gpg] https://packages.adoptium.net/artifactory/deb noble main" > /etc/apt/sources.list.d/adoptium.list \
    && apt-get update && apt-get install -y --no-install-recommends "temurin-21-jdk=${TEMURIN_VERSION}" \
    && rm -rf /var/lib/apt/lists/*
ENV JAVA_HOME=/usr/lib/jvm/temurin-21-jdk-amd64

# GitHub CLI from the official apt repo (signed keyring); GitHub-hosted runners ship it and workflows (apk-latest release) call it.
RUN mkdir -p -m 755 /etc/apt/keyrings \
    && curl -fsSL https://cli.github.com/packages/githubcli-archive-keyring.gpg -o /etc/apt/keyrings/githubcli-archive-keyring.gpg \
    && chmod go+r /etc/apt/keyrings/githubcli-archive-keyring.gpg \
    && echo "deb [arch=amd64 signed-by=/etc/apt/keyrings/githubcli-archive-keyring.gpg] https://cli.github.com/packages stable main" > /etc/apt/sources.list.d/github-cli.list \
    && apt-get update && apt-get install -y --no-install-recommends gh \
    && rm -rf /var/lib/apt/lists/* \
    && gh --version

# Non-root user (the base image's default uid-1000 user is not needed).
RUN (getent group ${RUNNER_GID} >/dev/null || groupadd -g ${RUNNER_GID} runner) \
    && (getent passwd ${RUNNER_UID} >/dev/null && userdel -r "$(getent passwd ${RUNNER_UID} | cut -d: -f1)" || true) \
    && useradd -m -u ${RUNNER_UID} -g ${RUNNER_GID} -s /bin/bash runner

# Android SDK (cmdline-tools checksum verified; licenses accepted for this CI image).
ENV ANDROID_HOME=/opt/android-sdk ANDROID_SDK_ROOT=/opt/android-sdk
RUN mkdir -p ${ANDROID_HOME}/cmdline-tools \
    && curl -fsSL -o /tmp/cmdtools.zip https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_BUILD}_latest.zip \
    && echo "${CMDLINE_TOOLS_SHA256}  /tmp/cmdtools.zip" | sha256sum -c - \
    && unzip -q /tmp/cmdtools.zip -d ${ANDROID_HOME}/cmdline-tools \
    && mv ${ANDROID_HOME}/cmdline-tools/cmdline-tools ${ANDROID_HOME}/cmdline-tools/latest \
    && rm /tmp/cmdtools.zip \
    && (yes || true) | ${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager --licenses >/dev/null \
    && ${ANDROID_HOME}/cmdline-tools/latest/bin/sdkmanager "platform-tools" "platforms;${ANDROID_PLATFORM}" "build-tools;${ANDROID_BUILD_TOOLS}" "${ANDROID_NDK}" >/dev/null \
    && chown -R ${RUNNER_UID}:${RUNNER_GID} ${ANDROID_HOME}
ENV ANDROID_NDK_HOME=${ANDROID_HOME}/ndk/27.2.12479018
ENV PATH=${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${PATH}

# GitHub Actions runner (pinned, checksum verified).
WORKDIR /home/runner/actions-runner
RUN curl -fsSL -o runner.tgz https://github.com/actions/runner/releases/download/v${RUNNER_VERSION}/actions-runner-linux-x64-${RUNNER_VERSION}.tar.gz \
    && echo "${RUNNER_SHA256}  runner.tgz" | sha256sum -c - \
    && tar xzf runner.tgz && rm runner.tgz \
    && ./bin/installdependencies.sh >/dev/null \
    && rm -rf /var/lib/apt/lists/*

# Build-time self-check: fails the build if the toolchain is incomplete.
RUN java -version \
    && gh --version \
    && sdkmanager --list_installed | grep -E 'platforms;android-36|build-tools;36.0.0' \
    && make --version \
    && test -x ${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android21-clang++ \
    && fc-list | grep -qi dejavu \
    && ldconfig -p | grep -q libGL.so.1 \
    && ldconfig -p | grep -q libicu \
    && test -x /home/runner/actions-runner/run.sh

COPY entrypoint.sh /usr/local/bin/entrypoint.sh
COPY hooks/job-completed.sh /opt/runner-hooks/job-completed.sh
RUN chmod +x /usr/local/bin/entrypoint.sh /opt/runner-hooks/job-completed.sh \
    && mkdir -p /home/runner/_work /home/runner/.gradle /home/runner/runner-config /artifacts \
    && chown -R ${RUNNER_UID}:${RUNNER_GID} /home/runner /artifacts

ENV RUNNER_WORKDIR=/home/runner/_work \
    GRADLE_USER_HOME=/home/runner/.gradle \
    CI_ARTIFACTS_DIR=/artifacts \
    RUNNER_CONFIG_DIR=/home/runner/runner-config \
    ACTIONS_RUNNER_HOOK_JOB_COMPLETED=/opt/runner-hooks/job-completed.sh \
    DISPLAY=:99

USER runner
ENTRYPOINT ["/usr/bin/tini", "--", "/usr/local/bin/entrypoint.sh"]
