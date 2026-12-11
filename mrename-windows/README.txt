M Rename  -  BATCH FILE RENAMER      version 1.0.1
=====================================================

Renames any number of files in one go. Pick what you want at the top:

  Text and numbers   you type a name and the numbers are filled in beside
                     it: Holiday 01.jpg, Holiday 02.jpg, Holiday 03.jpg ...
                     The numbering runs from 1 to the number of files, so
                     there are no numbers to type.
  Numbers only       the files become numbers only: 01.jpg, 02.jpg, 03.jpg
                     ... In this mode you set the first number and the last.

Only the fields the chosen mode uses are shown.

HOW TO USE
  1. Open MRename.exe. No install, no internet needed.
  2. Add the files in one of three ways:
       - press "Add files" and pick them
       - drop them on the window
       - drop them on the MRename.exe icon in Explorer
  3. Pick "Text and numbers" or "Numbers only" at the top.
  4. Text and numbers: type the name you want in NAME.
     Numbers only: type the first number in FROM NUMBER and the last number
     in TO NUMBER. The last number follows the number of files on its own
     until you type your own.
  5. In text mode, pick what goes between the name and the number:
       Space       Holiday 01.jpg
       Underscore  Holiday_01.jpg
       Dash        Holiday-01.jpg
       None        Holiday01.jpg
  6. "Pad the numbers" keeps the numbers the same width: 01, 02 ... 10, 11.
     Turn it off and they are 1, 2 ... 10, 11.
  7. Every row shows the name a file has now and the name it will get. In
     numbers mode, the last number in the list is the last number you typed,
     so files past it keep their names and the program says so.
  8. Press "Rename files". The files change on disk straight away, and the
     list shows every name that changed.
  9. Press "Undo" to put the old names back.

GOOD TO KNOW
  - The extension never changes: a .jpg stays a .jpg, a .zip stays a .zip.
  - Files keep the folder they are in; nothing is moved.
  - A file is never overwritten. If the name a file would get is already
    taken, that file is left alone and the result says so.
  - The list is sorted by the name, reading the numbers the way a person
    does, so 2 comes before 10 and IMG_9 comes before IMG_10.
  - The X at the end of a row takes that file out of the list.
  - Switching between the two modes changes the preview straight away.
  - It works on any screen and any display scaling.

WHAT IT LEAVES BEHIND
  Only the new names, and a small log in %LOCALAPPDATA%\M Rename\log.txt

Designed by Mohamed Ibrahim
(c) 2027 All rights reserved
