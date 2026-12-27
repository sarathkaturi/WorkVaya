# WorkVaya

### Find Work. Offer Skills. Connect Communities.

**A Unified Digital Platform for Employment and Community Services**

![Android](https://img.shields.io/badge/Platform-Android-green?logo=android)
![Version](https://img.shields.io/badge/Version-1.0.0-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-Android-purple?logo=kotlin)
![License](https://img.shields.io/badge/Project-Academic-orange)

[![Download APK](https://img.shields.io/badge/Download-WorkVaya%20APK-brightgreen?style=for-the-badge&logo=android)](https://github.com/sarathkaturi/WorkVaya/releases/download/v1.0.0/WorkVaya-v1.apk)

[Download Application](https://github.com/sarathkaturi/WorkVaya/releases/latest) | [Installation Guide](Installation%20Process.md) | [View Releases](https://github.com/sarathkaturi/WorkVaya/releases)

---

## About WorkVaya

WorkVaya is an Android application that connects customers with nearby skilled workers and local service providers.

People often find it difficult to locate reliable workers for everyday services such as electrical repairs, plumbing, appliance maintenance and cleaning. At the same time, many skilled workers depend on personal contacts and recommendations to find work.

WorkVaya brings these users together through a single application. Customers can discover services, post their requirements, receive quotations and book appointments. Workers can showcase their skills, find nearby opportunities and manage their bookings.

The application also provides a foundation for employment-related services and community development.

WorkVaya was developed as a Community Service Project (CSP) at Kalasalingam Academy of Research and Education.

---

## Project Objectives

- Make local services easier to discover and access.
- Help skilled workers find nearby work opportunities.
- Improve communication between customers and workers.
- Provide transparency in service pricing and quotations.
- Simplify appointment scheduling and booking management.
- Support digital participation among local communities.
- Provide convenient payment options for completed services.

---

## Key Features

### 1. Customer Workspace

- Discover nearby services and service providers.
- Search and filter available services.
- View worker profiles and service details.
- Compare service prices and estimated durations.
- Post service requirements with an expected budget.
- Receive and compare quotations from workers.
- Schedule appointments and manage bookings.
- View payment history and receipts.

### 2. Worker Workspace

- Create and manage a worker profile.
- Add professional skills and service information.
- Publish services with pricing and estimated duration.
- Discover nearby customer requirements.
- Submit quotations for available work.
- Accept or decline booking requests.
- Manage ongoing and completed appointments.
- View earnings and payment history.

### 3. Unified User Account

- Google Sign-In and email-based authentication.
- Customer and Worker workspace switching.
- Access to both workspaces through a single account.
- Account-specific profile photographs.
- Cloud-based profile storage.
- Account recovery and profile management.

### 4. Location-Based Service Discovery

- GPS-based location detection.
- Manual location selection.
- PIN code and area-based matching.
- Adjustable search radius.
- Nearby worker and service discovery.
- Protection of exact customer addresses in public requests.

### 5. Digital Identity

Every eligible user can access a WorkVaya Digital ID containing account information and a unique QR code.

- Unique WorkVaya ID.
- User name and profile photograph.
- Account role.
- Scannable QR code.
- Account status and membership date.
- Digital ID download and sharing.
- QR code regeneration.
- Privacy controls for public profile sharing.

The Digital ID allows users to check WorkVaya account information. It does not represent government-issued identity verification.

### 6. Appointment Scheduling

- Interactive calendar for date selection.
- Date-only service requests and quotations.
- Appointment scheduling between 9:00 AM and 9:00 PM IST.
- Prevention of past-date and elapsed-time bookings.
- Appointment confirmation and status tracking.

### 7. Customer and Worker Communication

- Mobile number management.
- Contact sharing with user consent.
- Direct phone dialer integration.
- Call Worker and Call Customer options.
- Navigation assistance for workers.
- Restricted contact access during eligible bookings.

### 8. Payments and Earnings

WorkVaya supports direct payments between customers and service providers.

- Dynamic UPI QR code generation.
- Payment amount based on the confirmed booking price.
- Direct payment through compatible UPI applications.
- Cash payment support.
- Manual payment confirmation by workers.
- Downloadable payment receipts.
- Payment and earnings history.

Payments are made directly to the service provider. WorkVaya does not hold customer funds or deduct commissions in V1.

Workers must verify that they have received the payment before confirming it in the application.

### 9. Notifications

- Booking updates.
- Service request updates.
- Quotation notifications.
- Payment confirmation updates.
- Account-related notifications.

### 10. Employment and Community Services

WorkVaya includes interfaces for employment opportunities and additional community services.

The primary focus of Version 1 is the local service marketplace. Wider employment and recruitment workflows are planned for further development.

---

## How WorkVaya Works

WorkVaya provides two ways for customers to find and book services.

### Method 1 — Book an Existing Service

1. A worker publishes a service with its price and estimated duration.
2. The customer searches for the required service.
3. The customer reviews the worker's profile and service details.
4. The customer selects a suitable appointment date and time.
5. The customer submits a booking request.
6. The worker accepts or declines the request.
7. Both users can communicate after booking acceptance, subject to contact sharing consent.
8. The worker completes the service.
9. The customer pays through UPI or cash.
10. The worker confirms payment and a receipt becomes available.

### Method 2 — Post a Service Requirement

1. The customer selects Post a Request.
2. The customer describes the required service.
3. The customer enters an expected budget, preferred date and location.
4. Nearby eligible workers discover the requirement.
5. Interested workers submit quotations.
6. The customer compares the available quotations.
7. The customer selects a suitable quotation and confirms an appointment.
8. A booking is created using the agreed quotation price.
9. The service is completed and payment is made.
10. The worker confirms receipt of payment.

---

## Example Use Case

A customer needs an air conditioner repaired and has an expected budget of ₹400.

The customer posts a service request through WorkVaya. Nearby AC technicians can view the request and submit quotations.

The customer selects a suitable technician offering the service for ₹400 and confirms an appointment.

After completing the service, the technician generates a payment QR code for ₹400. The customer scans the QR code using a compatible UPI application and authorizes the payment.

The technician checks the received payment and confirms it in WorkVaya. Both users can then access the payment receipt.

---

## Technology Stack

| Technology | Purpose |
|---|---|
| Kotlin | Android application development |
| Jetpack Compose | User interface development |
| Material Design 3 | Application design components |
| Retrofit | API communication |
| OkHttp | Network communication |
| Firebase Authentication | User authentication |
| Cloud Firestore | Profile and workspace restoration |
| NestJS | Backend application framework |
| Node.js | Backend runtime environment |
| TypeScript | Backend development |
| PostgreSQL | Relational database |
| Prisma ORM | Database management |
| Supabase Storage | Profile photograph storage |
| MapLibre | Map and location interface |
| ZXing | QR code generation |
| UPI | Direct digital payments |
| Render | Backend and database hosting |
| Git and GitHub | Version control and application distribution |

---

## System Architecture

```mermaid
flowchart TD
    A[Customer and Worker] --> B[WorkVaya Android Application]

    B --> C[Firebase Authentication]
    B --> D[Cloud Firestore]
    B --> E[Retrofit and OkHttp]
    B --> F[External UPI Applications]

    E --> G[NestJS Backend API]

    G --> C
    G --> H[Prisma ORM]
    G --> I[Supabase Storage]

    H --> J[(PostgreSQL Database)]
```

The Android application provides the interface for customers and workers. Firebase handles user authentication, while Cloud Firestore supports profile and workspace restoration.

The NestJS backend manages service listings, customer requirements, quotations, bookings and payment records. PostgreSQL stores application data, and Supabase Storage manages profile photographs.

UPI transactions are completed through external payment applications.

---

## Application Workflow

```mermaid
flowchart TD
    A[Open WorkVaya] --> B[Login or Register]
    B --> C[Complete Profile]
    C --> D{Select Workspace}

    D -->|Customer| E[Find Services or Post a Request]
    D -->|Worker| F[Publish Services or Submit Quotations]

    E --> G[Booking and Appointment Confirmation]
    F --> G

    G --> H[Customer and Worker Communication]
    H --> I[Service Completion]
    I --> J{Payment Method}

    J -->|UPI| K[Scan QR or Open UPI App]
    J -->|Cash| L[Pay in Cash]

    K --> M[Worker Confirms Payment]
    L --> M

    M --> N[Receipt and Payment History]
```

---

## Project Structure

```text
WorkVaya/
│
├── workvaya-project/
│   │
│   ├── app/
│   │   └── src/
│   │       ├── main/
│   │       │   ├── java/
│   │       │   ├── res/
│   │       │   └── AndroidManifest.xml
│   │       └── test/
│   │
│   ├── backend/
│   │   ├── src/
│   │   ├── prisma/
│   │   │   ├── migrations/
│   │   │   └── schema.prisma
│   │   ├── test/
│   │   └── package.json
│   │
│   ├── gradle/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   └── gradlew.bat
│
├── Installation Process.md
└── README.md
```

---

## Download and Installation

### Android Application

| Application Details | Information |
|---|---|
| Application Name | WorkVaya |
| Release Version | 1.0.0 |
| Platform | Android |
| Minimum Android Version | Android 7.0 (API 24) |
| File Format | APK |
| File Name | WorkVaya-v1.apk |
| File Size | Approximately 84.67 MiB |
| Internet Connection | Required for online features |
| Distribution | GitHub Releases |

### Installation Steps

1. Download the WorkVaya APK using the button below.
2. Open the downloaded APK on your Android device.
3. Allow installation from the trusted download source if requested.
4. Tap Install and wait for the installation to complete.
5. Open WorkVaya.
6. Register or sign in to your account.
7. Complete your profile and select your preferred workspace.

[![Download WorkVaya](https://img.shields.io/badge/DOWNLOAD-WORKVAYA%20V1-success?style=for-the-badge&logo=android)](https://github.com/sarathkaturi/WorkVaya/releases/download/v1.0.0/WorkVaya-v1.apk)

For detailed installation instructions, refer to the [Installation Guide](Installation%20Process.md).

---

## Developer Setup

### Prerequisites

- Android Studio
- Android SDK Platform 37
- JDK 21
- Git
- Node.js and npm
- PostgreSQL
- Firebase project
- Supabase Storage

### Clone the Repository

```bash
git clone https://github.com/sarathkaturi/WorkVaya.git
```

### Open the Project

```bash
cd WorkVaya/workvaya-project
```

Open the project directory in Android Studio and allow Gradle to synchronize.

Configure the required Firebase services, Android SDK, development signing key and backend API settings.

### Build the Android Application

For Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

### Run Android Unit Tests

```powershell
.\gradlew.bat testDebugUnitTest
```

### Backend Setup

Navigate to the backend directory.

```bash
cd backend
```

Install the required dependencies.

```bash
npm ci
```

Configure the environment variables using the provided `.env.example` as a reference.

Generate the Prisma client.

```bash
npx prisma generate
```

Apply the database migrations to your configured development database.

```bash
npx prisma migrate deploy
```

Start the development server.

```bash
npm run start:dev
```

Additional configuration instructions are available in the [Installation Guide](Installation%20Process.md).

---

## Testing and Validation

The following results were recorded during WorkVaya V1 development and testing.

| Testing Component | Result |
|---|---|
| Android Unit Tests | 42/42 Passed |
| Backend Automated Tests | 17/17 Passed |
| Prisma Schema Validation | Passed |
| Backend Build | Passed |
| Android Debug Build | Passed |
| Android Release Build | Passed |
| APK Signature Verification | Passed |
| Database Migrations | 5 Successfully Applied |
| Physical Device Testing | Completed by the project team |

Testing covered account management, workspace switching, service requests, quotations, appointment scheduling, media management, contact privacy and payment workflows.

---

## Privacy and Security

WorkVaya includes the following privacy and security measures:

- Firebase-based user authentication.
- Account-specific profile photograph storage.
- User consent for public profile photographs.
- Restricted contact sharing between booking participants.
- Protection of exact customer addresses in public service requests.
- Server-side management of storage credentials.
- Token-based Digital ID verification.
- Separation of Digital ID and payment QR codes.
- User-controlled privacy settings.

Sensitive credentials, private signing keys and production environment files are excluded from the public repository.

---

## Community Impact

WorkVaya aims to support local communities by making skilled workers and everyday services easier to discover.

The platform is designed to:

- Improve visibility for local workers.
- Reduce dependence on personal referrals.
- Help customers compare service quotations.
- Simplify communication between customers and workers.
- Encourage digital participation in rural and urban communities.
- Support local employment opportunities.

The actual social and economic impact of the application will be evaluated through field studies, user feedback and continued community participation.

---

## Future Scope

- Advanced employment and recruitment services.
- Regional language support.
- In-app messaging.
- Automated payment gateway integration.
- Advanced worker verification.
- Improved accessibility.
- Customer ratings and reviews.
- Intelligent service recommendations.
- Web-based application.
- Wider community deployment and testing.

---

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

---

## Disclaimer

WorkVaya is developed for academic and community service purposes.

Version 1 focuses on local service discovery, quotations, appointments and direct payments. Some additional employment and community-service interfaces may contain demonstration data or require further development.

UPI transactions are processed through external payment applications. WorkVaya records payment acknowledgements based on worker confirmation and does not independently verify bank settlement.

---

## Important Links

- [GitHub Repository](https://github.com/sarathkaturi/WorkVaya)
- [Download WorkVaya APK](https://github.com/sarathkaturi/WorkVaya/releases/download/v1.0.0/WorkVaya-v1.apk)
- [Installation Guide](Installation%20Process.md)
- [Latest Release](https://github.com/sarathkaturi/WorkVaya/releases/latest)
- [All Releases](https://github.com/sarathkaturi/WorkVaya/releases)

---

<div align="center">

### WorkVaya

**Find Work. Offer Skills. Connect Communities.**

Developed as a Community Service Project at Kalasalingam Academy of Research and Education.

</div>
