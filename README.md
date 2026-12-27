# WORKVAYA

### Find Work. Offer Skills. Connect Communities.

**A Unified Digital Platform for Employment and Community Services**

![Android](https://img.shields.io/badge/Platform-Android-green?logo=android)
![Version](https://img.shields.io/badge/Version-1.0.0-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-Android-purple?logo=kotlin)
![GitHub](https://img.shields.io/badge/GitHub-Public-black?logo=github)

[![Download APK](https://img.shields.io/badge/Download-WorkVaya%20APK-brightgreen?style=for-the-badge&logo=android)](https://github.com/sarathkaturi/WorkVaya/releases/latest)

[GitHub Repository](https://github.com/sarathkaturi/WorkVaya) | [Download Latest Release](https://github.com/sarathkaturi/WorkVaya/releases/latest) | [Installation Guide](Installation%20Process.md)

---

## About WorkVaya

**WorkVaya** is an Android-based digital platform designed to connect customers, local service providers, job seekers and employers through a unified application.

The main objective is to make local employment opportunities and everyday services easier to discover and access.

WorkVaya provides two ways to arrange local services:

1. **Find Services:** Customers can discover published services, compare prices and durations, and request bookings.
2. **Post a Requirement:** Customers can describe a service they need and receive quotations from nearby eligible workers.

Users can switch between Customer and Worker workspaces using a single account.

Developed as a Community Service Project (CSP) at Kalasalingam Academy of Research and Education.

## The Problem We Aim to Solve

People often depend on personal contacts and recommendations to find workers or employment opportunities.

For example:

- A customer may know a mechanic who repairs air conditioners but may not know that the same person can repair plumbing problems.
- Skilled workers may not have enough visibility to reach nearby customers.
- Customers may find it difficult to compare service prices and estimated completion times.
- Job seekers may struggle to discover relevant employment opportunities.

WorkVaya aims to reduce these difficulties by bringing local service discovery and employment-related interfaces together in one application.

## Key Features

### 1. Customer Workspace

- Discover available local services.
- Search published services.
- View provider information.
- Compare prices and estimated durations.
- Request service appointments.
- Post requirements for services that are not listed.
- Compare quotations from eligible workers.
- View booking information and status.

### 2. Worker Workspace

- Create and manage worker profiles.
- Publish services with pricing and estimated duration.
- Receive direct booking requests.
- Discover nearby customer requirements.
- Submit quotations for customer requests.
- Manage booking responses.
- Maintain worker account information.

### 3. Unified User Account

- One account for multiple workspaces.
- Switch between Customer and Worker roles.
- Maintain a unified identity.
- Restore workspace selection.
- Access role-specific dashboards.

### 4. Location-Based Discovery

- GPS-based location discovery.
- Location permission support.
- PIN code and manual area selection.
- Nearby service requirement discovery.
- Approximate location-based matching.

### 5. Digital Identity

- Permanent WorkVaya user identity.
- Digital ID interface.
- QR-based identity verification interface.
- Account and profile information.

### 6. Employment and Community Services

The wider application includes interfaces and navigation categories for employment, recruitment, learning and other community services.

Some of these areas may use demonstration data or prototype screens and require separate verification.

## How WorkVaya Works

### Journey 1: Book an Existing Service

1. A worker publishes an available service.
2. A customer opens Find Services.
3. The customer searches for the required service.
4. The application displays matching published services.
5. The customer checks the price, duration and provider information.
6. The customer submits a booking request.
7. The worker accepts or declines the request.
8. The customer views the booking status.

**Important:** Sending a booking request does not automatically confirm an appointment.

### Journey 2: Request an Unlisted Service

1. A customer opens the service request section.
2. The customer describes the required work.
3. The customer provides a budget, preferred schedule and approximate area.
4. Eligible nearby workers can discover the requirement.
5. Workers submit quotations.
6. The customer compares prices, durations and worker messages.
7. The customer selects one quotation.
8. The selected quotation determines the booking price.

## Technology Stack

| Technology | Purpose |
|---|---|
| Kotlin | Android development |
| Jetpack Compose | Android user interface |
| Material Design 3 | UI components |
| Retrofit | API communication |
| OkHttp | Network communication |
| Firebase Authentication | User authentication |
| Firestore | Profile and workspace restoration |
| NestJS | Backend framework |
| Node.js | Backend runtime |
| TypeScript | Backend programming |
| PostgreSQL | Relational database |
| Prisma ORM | Database management |
| Supabase Storage | Intended media storage |
| Render | Backend hosting |
| Git and GitHub | Version control |

## System Architecture

```text
             WORKVAYA USERS
                    |
                    v
           ANDROID APPLICATION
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
                    v
          FIREBASE / STORAGE
```

The Android application communicates with the backend API for supported server-side operations. Firebase and storage services provide additional authentication and data capabilities.

## Project Structure

```text
WorkVaya/
│
├── workvaya-project/
│   ├── app/
│   │   └── Android application source
│   │
│   ├── backend/
│   │   └── Backend API source
│   │
│   ├── database/
│   │   └── Database resources
│   │
│   ├── docs/
│   │   └── Project documentation
│   │
│   └── gradle/
│       └── Gradle configuration
│
├── Installation Process.md
└── README.md
```

## Download and Installation

### Android Users

1. Visit the official WorkVaya GitHub Releases page.
2. Download `WorkVaya-v1.apk`.
3. Open the downloaded APK.
4. Allow installation from the trusted download source if Android requests permission.
5. Tap Install.
6. Open WorkVaya after installation.

**APK Information**

| Detail | Value |
|---|---|
| Application | WorkVaya |
| Version | 1.0.0 |
| Platform | Android |
| File | WorkVaya-v1.apk |
| Size | Approximately 84.67 MiB |
| Release | Initial Release |

[DOWNLOAD WORKVAYA V1.0.0](https://github.com/sarathkaturi/WorkVaya/releases/latest)

For detailed instructions, see [Installation Process.md](Installation%20Process.md).

### Developers

Clone the repository:

```bash
git clone https://github.com/sarathkaturi/WorkVaya.git
```

Navigate into the repository:

```bash
cd WorkVaya
```

Open the Android project in Android Studio and configure the required SDK, Gradle environment, Firebase services and backend settings.

Refer to the individual project configuration files before building or running the application.

## Project Status

**Current Release: V1.0.0**

WorkVaya is an Android prototype focused on local service discovery, quoting and booking.

Documented automated testing evidence includes:

- 33/33 Android tests reported as passing.
- 10/10 backend tests reported as passing.
- Temporary integration testing of service publishing, quotations and quotation selection.

These results describe software testing and do not establish that every feature works in the live deployment.

### Features Requiring Further Verification

- Live profile photo upload and storage.
- QR code regeneration and verification.
- Complete live backend integration.
- End-to-end booking and quotation workflows using separate accounts.
- Employment and other wider application workflows.

Some interfaces may use demonstration data.

Online payments, a public work portfolio and a web marketplace are outside the revised V1 scope.

## Privacy and Security

WorkVaya is designed with privacy considerations, including:

- Approximate location for nearby service discovery.
- Protection of exact customer addresses in public request feeds.
- Sharing service addresses with the selected worker.
- Server-side management of storage credentials.
- Separate account and identity verification indicators.

Actual privacy and security behavior requires verification against the deployed application and backend.

## Future Scope

- Improved employment and recruitment workflows.
- Regional language support.
- Enhanced accessibility.
- Advanced location-based discovery.
- Additional backend integrations.
- Improved notifications and communication.
- Further community field testing.
- Web application development.
- Additional identity verification capabilities.

## Community Impact

WorkVaya aims to support local communities by:

- Improving the discoverability of skilled workers.
- Helping customers compare service offers.
- Supporting access to employment information.
- Connecting people with nearby service providers.
- Encouraging digital participation in rural and urban communities.

Community benefits must be evaluated through actual field observations and participant feedback.

## Project Team

| Team Member |
|---|
| V. Hemanth Chowdary |
| K. Sarath Kumar |
| Y. Tharun Kumar |
| M. Bala Maruthi |

### Project Guide

**Dr. K. S. Kannan**

### Institution

**Kalasalingam Academy of Research and Education**

Department of Computer Science and Engineering  
School of Computing

**Course:** Community Service Project (216CSE4221)

**Academic Year:** 2026–2027

## Disclaimer

WorkVaya is developed for academic and community service purposes.

This release is an Android prototype. Certain interfaces and workflows may use demonstration data or require additional server-side verification.

Do not treat demonstration transactions, simulated records or unverified features as real-world completed services or payments.

## Connect With Us

- [GitHub Repository](https://github.com/sarathkaturi/WorkVaya)
- [All Releases](https://github.com/sarathkaturi/WorkVaya/releases)
- [Download Latest APK](https://github.com/sarathkaturi/WorkVaya/releases/latest)

---

### WORKVAYA

**Find Work. Offer Skills. Connect Communities.**

Developed as a Community Service Project (216CSE4221).

Kalasalingam Academy of Research and Education  
Department of Computer Science and Engineering  
Academic Year 2026–2027
