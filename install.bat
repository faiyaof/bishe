@echo off
echo ========================================
echo Install Dependencies
echo ========================================
echo.

echo [1/3] Installing Flask dependencies...
cd analysis
pip install -r requirements.txt
cd ..

echo.
echo [2/3] Installing Vue dependencies...
cd frontend
npm install
cd ..

echo.
echo [3/3] Building Spring Boot...
cd backend
mvn clean package -DskipTests
cd ..

echo.
echo ========================================
echo Dependencies installed!
echo Now run start.bat to start the system
echo ========================================
pause
