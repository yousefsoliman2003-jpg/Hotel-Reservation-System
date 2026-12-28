Hotel Reservation System (Java SE 21)

A lightweight, full-stack web-based Hotel Reservation System built entirely from scratch using Java Standard Edition (OpenJDK 21) without any third-party frameworks. Developed as a running project for the Software Engineering (CSCI 2313) and Web & Multimedia Engineering (WDMM 3314) courses.

📋 Project Overview

The Hotel Reservation System automates room searching, online bookings, payment authorization, reservation cancellations, and hotel management reporting. The system follows a Three-Tier Architecture (Interface, Controls, and Entities) and was developed using the Incremental Process Model.

Key Features

• Role-Based Authentication (AuthControl): Secure login and session management for Guests, Receptionists, and Managers.
• Room Search & Booking (SearchScreen & BookingScreen): Real-time filtering of available rooms, automated stay duration & cost calculation, and simulated payment gateway authorization (TXN-...).
• Reservation Cancellation (BookingControl): Instant booking cancellation that automatically releases the room back into available inventory.
• Admin Dashboard & Reporting (AdminDashboard & ReportControl): Live occupancy rate calculation, total revenue tracking, and room inventory/pricing management (RoomControl).

🛠️ Tech Stack & Architecture

• Backend & Web Server: Java SE 21 (com.sun.net.httpserver.HttpServer, java.time, java.util) — Built from scratch with zero external frameworks.
• Frontend: Dynamic HTML5 & CSS3 generated server-side.
• Data Storage: Object-Oriented In-Memory Data Store (ArrayList & HashMap collections).

Three-Tier Package Structure

1. Interface (Boundary) Layer: LoginScreen, SearchScreen, BookingScreen, AdminDashboard
2. Controls Layer: AuthControl, RoomControl, BookingControl, ReportControl
3. Database (Entities) Layer: User, Room, Reservation, Payment

🚀 How to Compile and Run


Prerequisites

• Java Development Kit (JDK) 17 or 21+ installed on your machine.

Execution Steps

1. Clone the repository or download HotelReservationSystem.java:bash
git clone https://github.com/yousefsoliman2003-jpg/Hotel-Reservation-System.git
cd Hotel-Reservation-System
2. Compile the Java source file:bash
javac HotelReservationSystem.java
3. Run the application:bash
java HotelReservationSystem
4. Open your web browser and navigate to:text
http://localhost:8080

🔐 Demo Accounts

Use any of the following pre-seeded accounts to test different system roles (Password for all accounts: 123456):

Role	Email Address	Password	Permissions

Guest

	guest@hotel.com	123456	Search rooms, book & pay, cancel reservations
	
Receptionist

	reception@hotel.com	123456	Manage bookings and guest reservations
	
Manager

	manager@hotel.com	123456	View revenue/occupancy reports, add/update rooms



👤 Author

• Name: Yousef S. R. Siam

• Student ID: 120221683

• Supervisor: Dr. Abdelkareem Alashqar

• Date: December 2026
