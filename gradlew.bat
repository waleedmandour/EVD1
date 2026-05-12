@echo off
rem -----------------------------------------------------------------------------
rem Gradle start up script for Windows
rem -----------------------------------------------------------------------------
setlocal

set "DIRNAME=%~dp0"
set "APP_BASE_NAME=%~n0"
set "APP_HOME=%DIRNAME%"

if defined JAVA_HOME goto findJavaFromJavaHome
for %%I in (java.exe) do set "JAVA_EXE=%%~$PATH:I"
if defined JAVA_EXE goto init
echo.
echo ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.
echo.
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation.
goto end

:findJavaFromJavaHome
set "JAVA_EXE=%JAVA_HOME%\bin\java.exe"
if exist "%JAVA_EXE%" goto init
echo.
echo ERROR: JAVA_HOME is set to an invalid directory: %JAVA_HOME%
echo.
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation.
goto end

:init
set "GRADLE_OPTS=%GRADLE_OPTS%"
set "CLASSPATH=%APP_HOME%gradle\wrapper\gradle-wrapper.jar"

"%JAVA_EXE%" %GRADLE_OPTS% -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %*

:end
endlocal
