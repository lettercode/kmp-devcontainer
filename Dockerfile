ARG JAVA_VERSION=25
ARG NODE_VERSION=26

FROM eclipse-temurin:${JAVA_VERSION}-jdk-noble AS temurin

FROM node:${NODE_VERSION}-trixie

ARG GRADLE_VERSION=9.7.0
ARG GRADLE_SHA256=84fbba45c7f4c64abc77460e1c00f541e9f960e3c7ed2538f1ede19eacd873ae
ARG ANDROID_CMDLINE_TOOLS_VERSION=15859902
ARG ANDROID_CMDLINE_TOOLS_SHA256=4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583
ARG ANDROID_PLATFORM=android-37.2
ARG ANDROID_NDK_VERSION=30.0.16248370
ARG ANDROID_BUILD_TOOLS_VERSION=37.0.0
ARG RUST_TOOLCHAIN=stable

ENV JAVA_HOME=/opt/java/openjdk \
    ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    ANDROID_NDK_HOME=/opt/android-sdk/ndk/${ANDROID_NDK_VERSION} \
    ANDROID_NDK_ROOT=/opt/android-sdk/ndk/${ANDROID_NDK_VERSION} \
    RUSTUP_HOME=/home/node/.rustup \
    CARGO_HOME=/home/node/.cargo

COPY --from=temurin /opt/java/openjdk /opt/java/openjdk

ENV PATH=/home/node/.cargo/bin:/opt/gradle/bin:/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools:/opt/java/openjdk/bin:${PATH}

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        build-essential \
        ca-certificates \
        clang \
        cmake \
        curl \
        file \
        gcc-aarch64-linux-gnu \
        gcc-mingw-w64-x86-64 \
        git \
        libc6-dev-arm64-cross \
        libclang-dev \
        libnspr4 \
        libnss3 \
        libatk1.0-0t64 \
        libatk-bridge2.0-0t64 \
        libdbus-1-3 \
        libcups2t64 \
        libxkbcommon0 \
        libasound2t64 \
        libgbm1 \
        libxcomposite1 \
        libxdamage1 \
        libxfixes3 \
        libxrandr2 \
        libatspi2.0-0t64 \
        libssl-dev \
        lld \
        ninja-build \
        pkg-config \
        python3 \
        sudo \
        unzip \
        xz-utils \
        zip \
    && rm -rf /var/lib/apt/lists/*

RUN curl --fail --location --silent --show-error --retry 3 \
        "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip" \
        -o /tmp/gradle.zip \
    && echo "${GRADLE_SHA256}  /tmp/gradle.zip" | sha256sum --check - \
    && unzip -q /tmp/gradle.zip -d /opt \
    && ln -s "/opt/gradle-${GRADLE_VERSION}" /opt/gradle \
    && rm /tmp/gradle.zip

RUN mkdir -p /opt/android-sdk/cmdline-tools/latest \
    && curl -fsSL "https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_CMDLINE_TOOLS_VERSION}_latest.zip" -o /tmp/android-command-line-tools.zip \
    && echo "${ANDROID_CMDLINE_TOOLS_SHA256}  /tmp/android-command-line-tools.zip" | sha256sum -c - \
    && mkdir -p /tmp/android-command-line-tools \
    && unzip -q /tmp/android-command-line-tools.zip -d /tmp/android-command-line-tools \
    && mv /tmp/android-command-line-tools/cmdline-tools/* /opt/android-sdk/cmdline-tools/latest/ \
    && rm -rf /tmp/android-command-line-tools /tmp/android-command-line-tools.zip \
    && chown -R node:node /opt/android-sdk

USER node
WORKDIR /workspace

RUN mkdir -p /home/node/.android \
    && touch /home/node/.android/repositories.cfg \
    && yes | android sdk install \
        platform-tools \
        "ndk/${ANDROID_NDK_VERSION}" \
        "build-tools/${ANDROID_BUILD_TOOLS_VERSION}" \
    && yes | android sdk install --canary \
        "platforms/${ANDROID_PLATFORM}"

RUN curl --proto '=https' --tlsv1.2 -sSf https://sh.rustup.rs -o /tmp/rustup-init.sh \
    && sh /tmp/rustup-init.sh -y --no-modify-path --default-toolchain "${RUST_TOOLCHAIN}" --profile minimal \
    && rm /tmp/rustup-init.sh

USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends chromium \
    && rm -rf /var/lib/apt/lists/*
USER node

ENV CHROME_PATH=/usr/bin/chromium

CMD ["sleep", "infinity"]
