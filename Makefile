# Field Guide for Android. The JDK and the Android SDK are Homebrew's (openjdk@21, android-commandlinetools).
export JAVA_HOME ?= /opt/homebrew/opt/openjdk@21
export ANDROID_HOME ?= /opt/homebrew/share/android-commandlinetools

ADB := $(ANDROID_HOME)/platform-tools/adb
EMULATOR := $(ANDROID_HOME)/emulator/emulator
AVD ?= FieldGuideTablet
SYSTEM_IMAGE := system-images;android-37.0;google_apis;arm64-v8a
PACKAGE := io.github.scooper4711.fieldguide

.PHONY: test check app install run try stop emulator avd clean

test: ## The unit tests of the catalog, the browser and the skins, on this Mac (no emulator)
	./gradlew :catalog:test :browser:test :skins:test

check: ## What CI runs: tests, coverage, Lint and a build with the sample catalog (no Field Guide import)
	./gradlew :catalog:check :browser:check :skins:check :app:lintDebug :app:assembleDebug -PfieldGuide=sample

app: ## Build the debug APK
	./gradlew :app:assembleDebug

install: app ## Install it on the running emulator or the connected device
	$(ADB) install -r app/build/outputs/apk/debug/app-debug.apk

run: install ## Install and start it
	$(ADB) shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER \
		-n $(PACKAGE)/.MainActivity

avd: ## Create the tablet emulator once
	$(ANDROID_HOME)/cmdline-tools/latest/bin/avdmanager create avd --name $(AVD) --device pixel_tablet \
		--package "$(SYSTEM_IMAGE)"

try: app ## Start the tablet emulator if it isn't running, then install and start the app
	AVD=$(AVD) scripts/try.sh

stop: ## Shut the emulator down
	$(ADB) emu kill

emulator: ## Start the tablet emulator in a window, without the app
	$(EMULATOR) -avd $(AVD) -no-snapshot &

clean:
	./gradlew clean
