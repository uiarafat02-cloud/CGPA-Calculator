HSTU Smart CGPA



A Student Academic Performance Calculator for Hajee Mohammad Danesh Science \& Technology University (HSTU).



HSTU Smart CGPA is a Java-based web application designed to help HSTU students manage, calculate, and analyze their academic performance. It provides semester-wise SGPA, overall CGPA, target CGPA planning, grade simulation, and academic performance analytics through a user-friendly interface.



Your Academic Journey, Calculated.



\---



Overview



`Live link :` https://hstu-cgpa-calculator.vercel.app/



Managing academic results across multiple semesters can be challenging. HSTU Smart CGPA simplifies this process by allowing students to import their academic results, manage course information, calculate their GPA, and plan their future academic performance.



The application supports both automatic result import and manual course entry, giving students flexibility in managing their academic records.



Features



Academic Result Management



\- Import academic results from MyInfo HTML files.

\- Support for MHT/MHTML result files through the backend parser.

\- Manually add, edit, and manage course information.

\- Manage multiple student profiles.

\- Organize academic records semester-wise.



CGPA \& SGPA Calculation



\- Automatic semester-wise SGPA calculation.

\- Credit-weighted overall CGPA calculation.

\- Course-wise grade and grade-point management.

\- Configurable grading scale.

\- Configurable repeat-course calculation policies.

\- Excludes unpublished or missing grades from GPA calculations.



Academic Planning



\- Target CGPA planner to calculate the GPA required in remaining semesters.

\- What-if grade simulator to explore possible academic outcomes.

\- Track completed and registered credits.

\- Analyze academic progress.



Data Visualization \& Export



\- Academic performance charts using Chart.js.

\- Export academic data to CSV, PDF, and JSON.

\- JSON backup and restore support.



User Interface



\- Responsive interface for desktop and mobile devices.

\- Light and dark themes.

\- Bengali and English language support.

\- Semester-based academic dashboard.

\- Bootstrap 5 and Lucide icons.



Technology Stack



Category| Technologies

Language| Java 21

Backend| Spring Boot 3.4.3

Web Framework| Spring MVC

Template Engine| Thymeleaf

Database| SQLite

ORM| Spring Data JPA, Hibernate

Frontend| HTML5, CSS3, JavaScript

UI Framework| Bootstrap 5

Charts| Chart.js

Icons| Lucide

HTML Parsing| Jsoup

MHT/MHTML Parsing| Apache Mime4j

PDF Generation| OpenPDF

Validation| Jakarta Bean Validation

Build Tool| Maven

Testing| JUnit 5, Spring Boot Test



\#Project Structure

```



hstu-smart-cgpa/



│



├── src/



│   ├── main/



│   │   ├── java/



│   │   │   └── ...



│   │   └── resources/



│   │       ├── static/



│   │       │   ├── css/



│   │       │   ├── js/



│   │       │   └── ...



│   │       ├── templates/



│   │       └── application.properties



│   │



│   └── test/



│       └── java/



│



├── data/                 # Local SQLite database (generated)



├── pom.xml



├── README.md



└── .gitignore



```

The structure above is a high-level overview. Actual package and resource names may vary.



Getting Started



Prerequisites



Make sure you have installed:



\- Java Development Kit (JDK) 21

\- Apache Maven 3.9+

\- Git



Verify your installations:

```



java -version



mvn -version



git --version



```

1\. Clone the Repository



git clone https://github.com/Yea5inArafat/HSTU-Smart-CGPA-Calculator.git



2\. Navigate to the Project Directory



cd hstu-smart-cgpa



3\. Run Tests



mvn clean test



4\. Build the Application



mvn clean package



5\. Run the Application



java `-jar target/smart-cgpa-1.0.0.jar`



Alternatively, run directly using Maven:



mvn spring-boot:run



6\. Open in Your Browser



Visit:



`http://localhost:8080`



The application should now be running locally.



Database



HSTU Smart CGPA uses SQLite for local data persistence.



\- The database is stored in the "data/" directory.

\- The application creates the required data directory during startup.

\- Academic data is stored locally in the application database.

\- Database files are excluded from Git through ".gitignore".



Important: Keep a separate backup of your database if you want to preserve your academic records.



Result Import



Students can import their academic results using supported MyInfo result files.



General workflow:

```



1\\. Access your academic result through the HSTU MyInfo portal.



2\\. Save the relevant result page in a supported HTML or MHT/MHTML format.



3\\. Open HSTU Smart CGPA.



4\\. Select the result import option.



5\\. Upload the saved file.



6\\. Review the extracted academic information.



7\\. Confirm the imported data before saving.



```

Manual course entry is also available as an alternative.



MyInfo Portal: https://myinfo.hstu.ac.bd/home/past\_examinations



Never share your MyInfo password, session cookies, or authentication tokens with this application.



Calculation Notes



The application calculates SGPA and CGPA using credit-weighted grade points.



SGPA:



\[

SGPA = \\frac{\\sum (Credit \\times GradePoint)}{\\sum Credit}

]



Overall CGPA:



\[

CGPA = \\frac{\\text{Total Quality Points}}{\\text{Total Included Credits}}

]



Overall CGPA is calculated using course-level credits and grade points, rather than taking a simple average of semester GPAs.



Calculation results depend on the selected grading scale and repeat-course policy. Students should verify these settings against the applicable official HSTU academic regulations.



Testing



The project includes automated tests using JUnit 5 and Spring Boot Test.



Run the test suite:



mvn clean test



Build the application:



mvn clean package



Additional testing should cover:



\- Result import accuracy.

\- SGPA and CGPA calculations.

\- Repeat-course policies.

\- Database persistence.

\- CSV and PDF exports.

\- Mobile and desktop responsiveness.



Security \& Privacy



\- Do not submit MyInfo passwords or session credentials.

\- Review imported results before saving them.

\- Do not upload personal academic records to public repositories.

\- Keep database files and private backups out of version control.

\- Use HTTPS, authentication, and proper authorization before deploying a multi-user online version.



Current architecture: The application is designed for local, single-host use with multiple student profiles. Profile switching does not provide independent user authentication or secure multi-user data isolation.



Important Disclaimer



HSTU Smart CGPA is an independent student-developed academic calculation tool.



It is not an official HSTU examination result portal, and it is not affiliated with, endorsed by, or maintained by Hajee Mohammad Danesh Science \& Technology University unless officially authorized.



Calculated academic results are intended for personal academic tracking and planning. Always verify official results and academic regulations through the university.



Future Improvements



Potential future enhancements include:



\- Secure multi-user authentication and authorization.

\- Cloud-based academic data synchronization.

\- Improved mobile experience.

\- More comprehensive academic analytics.

\- Additional result-import formats.

\- Automated verification of grading rules against official academic regulations.



Contributing



Suggestions, bug reports, and feature requests are welcome.



If you find an issue or have an idea for improvement, please open a GitHub Issue.



Author



Md. Yeasin Arafat



`GitHub:` https://github.com/Yea5inArafat

`Portfolio:` https://yea5inarafat.vercel.app

`Facebook:` https://www.facebook.com/Yea5inArafat



\---



<p align="center">

&#x20; HSTU Smart CGPA<br>

&#x20; Your Academic Journey, Calculated.

</p>
