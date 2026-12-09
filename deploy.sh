#!/usr/bin/sh

./gradlew clean war 
scp -P 2222 build/libs/lab1.war s467205@helios.cs.ifmo.ru:~/lab1.war 
ssh -p 2222 s467205@helios.cs.ifmo.ru '~/glassfish7/bin/asadmin --port 24248 deploy --force=true ~/lab1.war'
echo done