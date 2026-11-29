# bttv-android builder
#
# Toolchain refreshed in 2026 (debian:buster is EOL). Port target: Twitch 32.2.0.
#   - apktool 3.0.3: the smali it produces must match what the patches expect
#     (32.2.0 needs it: compileSdk 36+ resources)
#   - JDK 11: required by Gradle 7.2 / Android Gradle Plugin 4.1.3 (mod/)
#   - build-tools 30.0.3 + android-30: what mod/*/build.gradle asks for (still ships dx)
#   - baksmali 2.4.0, build-companion 5.2.0
# Upgrade these together with the port to a newer Twitch version, not separately.

FROM eclipse-temurin:11-jdk-jammy

RUN apt-get update && \
    apt-get install --yes --no-install-recommends git wget curl unzip zip rsync jq python3 ca-certificates && \
    rm -rf /var/lib/apt/lists/*

WORKDIR /opt

#
# Android SDK (build tools + platform used by mod/)
#
ARG CMDLINE_TOOLS_VERSION=6858069
ENV ANDROID_SDK_ROOT=/opt/android-sdk-linux \
    ANDROID_HOME=/opt/android-sdk-linux \
    ANDROID_SDK=/opt/android-sdk-linux

RUN wget -q https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip && \
    unzip -q commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip && \
    rm commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip && \
    yes | cmdline-tools/bin/sdkmanager --sdk_root=${ANDROID_SDK_ROOT} --licenses > /dev/null && \
    cmdline-tools/bin/sdkmanager --sdk_root=${ANDROID_SDK_ROOT} "build-tools;30.0.3" "platforms;android-30" > /dev/null

#
# Jar tools
#
ARG APKTOOL_VERSION=3.0.3
ARG APKTOOL_SHA256=dbf930b076c6b9be08d57c449cacefc3bdd6b71ebd59b3066fc0e1f5b14f9423
ARG UBER_APK_SIGNER_VERSION=1.3.0
ARG BAKSMALI_VERSION=2.4.0
ARG BUILD_COMPANION_VERSION=5.2.0
# merges split apk bundles (apkmirror/Play) into one apk before apktool decodes it,
# otherwise references to density-split resources decode as @null
ARG APKEDITOR_VERSION=1.4.9

RUN curl -fsSLO https://github.com/iBotPeaches/Apktool/releases/download/v${APKTOOL_VERSION}/apktool_${APKTOOL_VERSION}.jar && \
    curl -fsSLO https://github.com/patrickfav/uber-apk-signer/releases/download/v${UBER_APK_SIGNER_VERSION}/uber-apk-signer-${UBER_APK_SIGNER_VERSION}.jar && \
    curl -fsSLO https://bitbucket.org/JesusFreke/smali/downloads/baksmali-${BAKSMALI_VERSION}.jar && \
    curl -fsSL -o build-companion https://github.com/bttv-android/build-companion/releases/download/v${BUILD_COMPANION_VERSION}/build-companion && \
    curl -fsSLO https://github.com/REAndroid/APKEditor/releases/download/V${APKEDITOR_VERSION}/APKEditor-${APKEDITOR_VERSION}.jar && \
    chmod +x build-companion && \
    sha256sum *.jar build-companion

ENV APKTOOL_PATH=/opt/apktool_${APKTOOL_VERSION}.jar \
    UBER_APK_SIGNER_PATH=/opt/uber-apk-signer-${UBER_APK_SIGNER_VERSION}.jar \
    BAKSMALI_PATH=/opt/baksmali-${BAKSMALI_VERSION}.jar \
    BUILD_COMPANION=/opt/build-companion \
    APKEDITOR_PATH=/opt/APKEditor-${APKEDITOR_VERSION}.jar

#
# Git (used by disassemble / patch to track the "base" tag)
#
RUN git config --global user.email "builder@bttv.local" && \
    git config --global user.name "bttv builder" && \
    git config --global init.defaultBranch master && \
    git config --global core.autocrlf false

#
# Environment
#
WORKDIR /usr/build

ENV DOCKER=true
RUN mkdir dist

# disable long-lived gradle daemon (so we do not cache lock files)
RUN mkdir -p ~/.gradle && echo "org.gradle.daemon=false" >> ~/.gradle/gradle.properties

#
# Repo
#
COPY disassemble disassemble
COPY build build
COPY buildsource buildsource
COPY patch patch
COPY initworkspace initworkspace

ENTRYPOINT [ "/bin/bash", "initworkspace" ]
