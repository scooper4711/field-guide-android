# Field Guide for Android. The JDK and the Android SDK are Homebrew's (openjdk@21, android-commandlinetools).
export JAVA_HOME ?= /opt/homebrew/opt/openjdk@21
export ANDROID_HOME ?= /opt/homebrew/share/android-commandlinetools

ADB := $(ANDROID_HOME)/platform-tools/adb
EMULATOR := $(ANDROID_HOME)/emulator/emulator
AVD ?= FieldGuideTablet
SYSTEM_IMAGE := system-images;android-37.0;google_apis;arm64-v8a
PACKAGE := io.github.scooper4711.fieldguide

.PHONY: test check limits hooks app release install run try stop emulator avd clean

test: ## The unit tests of the catalog, the browser, the skins, the lore, the books, the sync, the PDF reader and the app's backup rules, on this Mac (no emulator)
	./gradlew :catalog:test :browser:test :skins:test :lore:test :books:test :sync:test :pdf:testDebugUnitTest :kit-skins:test
	./gradlew :app:testDebugUnitTest -PfieldGuide=sample

check: ## What CI runs: tests, coverage, code limits, Lint and a build with the sample catalog (no Field Guide import)
	scripts/test-fetch-book-list.sh
	./gradlew :catalog:check :browser:check :skins:check :lore:check :books:check :sync:check :pdf:check :kit-skins:test :app:codeLimits :app:testDebugUnitTest :app:lintDebug \
		:app:assembleDebug :app:assembleRelease -PfieldGuide=sample

limits: ## The code limits (the Swift repos' SwiftLint limits) of every module, as the pre-commit hook runs them
	./gradlew --quiet codeLimits -PfieldGuide=sample

hooks: ## Use the repo's git hooks (.githooks): before a commit with Kotlin in it, `make limits`
	git config core.hooksPath .githooks

app: ## Build the debug APK
	./gradlew :app:assembleDebug

# Without the configuration cache, which would keep the password (read while configuring) in .gradle.
release: ## A signed release APK of the import beside this checkout; the key is the kit's make-release-key.sh's
	@password="$$(security find-generic-password -s field-guide-android-release -w)" \
		|| { echo "No release key's password in the keychain: kit/scripts/release/make-release-key.sh" >&2; exit 1; }; \
	FIELD_GUIDE_KEYSTORE="$${FIELD_GUIDE_KEYSTORE:-$$HOME/git/signing/android-key/field-guide-android.p12}" \
	FIELD_GUIDE_KEYSTORE_PASSWORD="$$password" ./gradlew :app:assembleRelease \
		--no-configuration-cache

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
