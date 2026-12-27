# WORKVAYA – INSTALLATION PROCESS

### Find Work. Offer Skills. Connect Communities.

**Application:** WorkVaya  
**Version:** 1.0.0  
**Platform:** Android  
**Release:** Initial Release  
**APK File:** WorkVaya-v1.apk

---

## 1. Introduction

WorkVaya is an Android application developed to connect customers, local service providers, job seekers and employers through a unified digital platform.

This document explains how to download, install and use WorkVaya on an Android smartphone. It also provides instructions for developers who want to access and work with the source code.

## 2. Download WorkVaya APK

The official WorkVaya Android APK is published through GitHub Releases.

### Official Download Link

**[DOWNLOAD WORKVAYA V1.0.0 – ANDROID APK](https://github.com/sarathkaturi/WorkVaya/releases/latest)**

### Application Details

| Information | Details |
|---|---|
| Application Name | WorkVaya |
| Version | 1.0.0 |
| Platform | Android |
| File Format | APK |
| APK Filename | WorkVaya-v1.apk |
| APK Size | Approximately 84.67 MiB |
| Release Type | Initial Release |
| Distribution | GitHub Releases |

### Download Instructions

1. Open the official WorkVaya GitHub Releases page.
2. Select the latest available release.
3. Scroll down to the Assets section.
4. Find `WorkVaya-v1.apk`.
5. Tap the APK filename.
6. Wait until the download is completed.
7. Open the downloaded file from your Downloads folder.

**Official Release:**  
https://github.com/sarathkaturi/WorkVaya/releases

## 3. Android Installation Procedure

Follow these steps to install WorkVaya on your Android smartphone.

### Step 1: Download the APK

1. Open Chrome or another browser on your Android device.
2. Visit:

   https://github.com/sarathkaturi/WorkVaya/releases/latest

3. Locate `WorkVaya-v1.apk` under Assets.
4. Download the APK.
5. Wait for the download to finish.

### Step 2: Allow Installation From the Download Source

Android may restrict installation of applications downloaded outside the Google Play Store.

If your device displays a security warning:

1. Open the installation settings shown in the warning.
2. Find the option called Install Unknown Apps or Allow From This Source.
3. Select the browser or file manager used to download the APK.
4. Enable permission for that source.
5. Return to the downloaded APK.

The settings location may differ depending on your Android version and smartphone manufacturer.

**Security Note:** Only allow installation from a source you trust. You can disable this permission after installing WorkVaya.

### Step 3: Install the Application

1. Open your Downloads folder.
2. Tap `WorkVaya-v1.apk`.
3. Review the installation prompt.
4. Tap the Install option.
5. Wait for Android to complete the installation.

### Step 4: Launch WorkVaya

1. Tap Open after installation.
2. Alternatively, find the WorkVaya icon in your application list.
3. Tap the icon to launch the application.
4. Follow the available application instructions.

**Installation Successful!**

WorkVaya is now installed on your Android smartphone.

## 4. First-Time Application Usage

After installation, users can explore the available application interfaces.

### Step 1: Open the Application

Launch WorkVaya using its application icon.

### Step 2: Account Access

Use the available registration or login interface to access your account.

### Step 3: Complete Your Profile

Provide the requested profile information and complete the applicable account requirements.

### Step 4: Select a Workspace

Explore the available workspaces:

- Customer Workspace
- Worker Workspace

Users with both roles can switch between the available workspaces using the same account.

### Step 5: Explore Application Features

Customers can explore published services, post requirements and manage booking requests.

Workers can publish services, discover nearby requirements and respond with quotations.

Some screens and workflows may require a working backend connection or may contain demonstration data.

## 5. System Requirements

The following are general requirements for installing and using the application.

| Requirement | Description |
|---|---|
| Device | Android smartphone |
| Application Format | APK |
| Storage | Sufficient available storage |
| Internet Connection | Required for network-dependent features |
| Location Services | Required for supported location-based features |
| Permissions | Grant applicable application permissions |

The exact minimum Android version and supported device architectures must be confirmed from the application's build configuration.

## 6. Common Installation Issues and Solutions

### Issue 1: App Not Installed

**Possible reasons:**
- Insufficient device storage.
- Incompatible Android version.
- Incompatible device architecture.
- Existing application has a different signing certificate.
- Incomplete or corrupted APK download.

**Solution:**

1. Check available device storage.
2. Download the APK again from the official GitHub release.
3. Verify that the download has completed.
4. Check device compatibility.
5. If an older version is installed, avoid uninstalling it unless you have considered the effect on its local data.

### Issue 2: Installation Blocked

**Solution:**

1. Open Android Settings.
2. Search for Install Unknown Apps.
3. Select the browser or file manager used for downloading.
4. Enable Allow From This Source temporarily.
5. Retry installation.

### Issue 3: Application Does Not Open

**Solution:**

1. Restart your smartphone.
2. Open WorkVaya again.
3. Check whether the APK is compatible with your Android device.
4. If the problem continues, report the device model and Android version.

### Issue 4: Login or Network Error

**Possible reasons:**
- Internet connection unavailable.
- Backend server unavailable.
- Firebase authentication configuration issue.
- Incorrect application or server configuration.

**Solution:**

1. Check your internet connection.
2. Retry the login operation.
3. Verify backend service availability.
4. Contact the development team if the issue continues.

### Issue 5: Location Not Available

**Solution:**

1. Enable location services on your device.
2. Grant the requested location permission.
3. Check the selected area or PIN code.
4. Use manual area selection if GPS is unavailable.

## 7. Developer Installation – Accessing Source Code

Developers can access the complete project repository through GitHub.

### GitHub Repository

https://github.com/sarathkaturi/WorkVaya

### Step 1: Install Required Development Tools

Install the tools needed for the relevant project components.

| Software | Purpose |
|---|---|
| Android Studio | Android application development |
| Android SDK | Android development environment |
| JDK | Java and Kotlin build environment |
| Git | Version control |
| Node.js | Backend runtime |
| npm | Backend package management |
| PostgreSQL | Relational database |
| Firebase Project | Authentication and Firebase services |

Use versions compatible with the project's existing configuration.

### Step 2: Clone the Repository

Open PowerShell, Command Prompt or a terminal.

Execute:

```bash
git clone https://github.com/sarathkaturi/WorkVaya.git
```

Navigate into the repository:

```bash
cd WorkVaya
```

### Step 3: Open the Android Project

1. Launch Android Studio.
2. Select Open.
3. Browse to the cloned WorkVaya repository.
4. Locate the Android project directory containing its Gradle settings.
5. Open that directory.
6. Allow Android Studio to synchronize the project.
7. Install any required SDK components.
8. Resolve any dependency or configuration errors.

### Step 4: Configure Android Services

Before running the application:

1. Inspect the Android application configuration.
2. Verify Firebase project configuration.
3. Check the application package configuration.
4. Verify the backend API base URL.
5. Review required Android permissions.
6. Confirm that the configured backend is accessible.

Do not upload private credentials or API secrets to GitHub.

### Step 5: Run the Android Application

1. Connect an Android smartphone using USB debugging, or open an Android emulator.
2. Select the appropriate application run configuration.
3. Wait for Gradle synchronization to complete.
4. Click Run in Android Studio.
5. Select your connected device.
6. Wait for the application to build and launch.

### Step 6: Generate an APK

To generate an APK through Android Studio:

1. Open the Android project.
2. Select Build from the menu.
3. Select Build Bundle(s) / APK(s).
4. Select Build APK(s).
5. Wait for the build process to finish.
6. Open the generated APK location using the build notification.

The generated output directory depends on the selected build variant and Gradle configuration.

## 8. Backend Setup

WorkVaya uses a NestJS and TypeScript backend.

The backend handles supported operations such as service listings, customer requirements, quotations and booking updates.

### Step 1: Locate the Backend Project

Open the cloned repository and identify the directory containing the backend `package.json`.

Navigate to that directory in your terminal.

### Step 2: Install Backend Dependencies

For an npm-based backend, execute:

```bash
npm install
```

### Step 3: Configure Environment Variables

Inspect the project's environment example file and backend configuration.

Configure the required values, including:

- PostgreSQL database connection.
- Firebase authentication verification.
- Backend port.
- Storage configuration.
- External service credentials.

Create a local environment file using the project's documented configuration.

Never commit `.env` files, passwords, private keys or service account credentials to GitHub.

### Step 4: Configure the Database

1. Install or access PostgreSQL.
2. Configure the database connection.
3. Inspect the Prisma schema.
4. Review the existing database migrations.
5. Follow the project's documented migration instructions.

Do not reset or delete an existing production database during development setup.

### Step 5: Start the Backend

Check the backend `package.json` for the available scripts.

Run the appropriate development command after completing the configuration.

Verify that the backend starts successfully and connects to the database.

## 9. Application Architecture

WorkVaya uses the following technology architecture:

```text
             ANDROID USERS
                   |
                   v
            WORKVAYA APP
                   |
             KOTLIN / COMPOSE
                   |
                   v
            RETROFIT / OKHTTP
                   |
                   v
               NESTJS API
                   |
               TYPESCRIPT
                   |
                   v
               PRISMA ORM
                   |
                   v
              POSTGRESQL
                   |
             ---------------
             |             |
             v             v
          FIREBASE      STORAGE
```

The Android application communicates with the backend API for supported server-side operations.

Firebase and storage services provide additional authentication, profile and media capabilities.

## 10. Testing and Verification Checklist

After installing or deploying WorkVaya, perform the following checks.

### Android Application

- [ ] APK downloads successfully.
- [ ] APK installs successfully.
- [ ] Application launches successfully.
- [ ] Login and registration interfaces open.
- [ ] Customer workspace opens.
- [ ] Worker workspace opens.
- [ ] Workspace switching works.
- [ ] Profile information can be accessed.
- [ ] Location permission handling works.

### Customer Features

- [ ] Published services can be searched.
- [ ] Service details are displayed.
- [ ] Price and duration are visible.
- [ ] Booking requests can be submitted.
- [ ] Customer requirements can be posted.
- [ ] Quotations can be compared.
- [ ] Booking status is displayed correctly.

### Worker Features

- [ ] Worker profile can be accessed.
- [ ] Services can be published.
- [ ] Direct booking requests can be viewed.
- [ ] Nearby requirements can be discovered.
- [ ] Quotations can be submitted.
- [ ] Booking requests can be accepted or declined.

### Additional Verification

- [ ] Profile photo upload works.
- [ ] Profile photo is restored after signing in on another device.
- [ ] QR verification works on a second device.
- [ ] QR regeneration invalidates the previous verification link.
- [ ] Booking and quotation results are consistent across two accounts.

Record successful and unsuccessful tests separately. Do not mark a feature as verified until the corresponding test has been completed.

## 11. Important Project Information

WorkVaya V1.0.0 is an Android prototype focused on local service discovery, quotations and bookings.

The wider application includes employment and additional community-service interfaces.

Some screens may use demonstration data, and not all workflows are necessarily connected to a live backend.

The revised V1 scope focuses on the Android local-services marketplace.

The following features are outside the revised V1 scope:

- Online payments.
- Public work portfolios.
- Web marketplace.

Live media storage, QR regeneration and complete end-to-end deployment behavior require further verification.

## 12. Support and Project Links

For application downloads, source code and project updates, use the following official links.

**GitHub Repository:**

https://github.com/sarathkaturi/WorkVaya

**Latest Android APK:**

https://github.com/sarathkaturi/WorkVaya/releases/latest

**All Releases:**

https://github.com/sarathkaturi/WorkVaya/releases

---

# WORKVAYA

### Find Work. Offer Skills. Connect Communities.

Developed as a Community Service Project (216CSE4221).

**Institution:** Kalasalingam Academy of Research and Education

**Department:** Computer Science and Engineering

**Academic Year:** 2026–2027
