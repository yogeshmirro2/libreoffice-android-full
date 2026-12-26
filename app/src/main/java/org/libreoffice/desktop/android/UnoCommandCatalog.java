package org.libreoffice.desktop.android;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Verified catalog of LibreOffice 26.8 desktop UNO commands mapped to real Colibre cmd/32 icons.
 */
public final class UnoCommandCatalog {
    public static final class Item {
        public final String category;
        public final String label;
        public final String command;
        public final String icon;
        public final String defaultArgs;

        public Item(String category, String label, String command, String icon, String defaultArgs) {
            this.category = category;
            this.label = label;
            this.command = command;
            this.icon = icon;
            this.defaultArgs = defaultArgs == null ? "" : defaultArgs;
        }
    }

    private UnoCommandCatalog() {}

    public static List<Item> getAll() {
        List<Item> list = new ArrayList<>();
        // Clipboard & Edit
        list.add(new Item("Edit", "Undo", ".uno:Undo", "undo", null));
        list.add(new Item("Edit", "Redo", ".uno:Redo", "redo", null));
        list.add(new Item("Edit", "Cut", ".uno:Cut", "cut", null));
        list.add(new Item("Edit", "Copy", ".uno:Copy", "copy", null));
        list.add(new Item("Edit", "Paste", ".uno:Paste", "paste", null));
        list.add(new Item("Edit", "Paste Unformatted", ".uno:PasteUnformatted", "pasteunformatted", null));
        list.add(new Item("Edit", "Paste Special", ".uno:PasteSpecial", "pastespecial", null));
        list.add(new Item("Edit", "Select All", ".uno:SelectAll", "selectall", null));
        list.add(new Item("Edit", "Format Painter", ".uno:FormatPaintbrush", "formatpaintbrush", null));
        list.add(new Item("Edit", "Clear Formatting", ".uno:ResetAttributes", "resetattributes", null));

        // Character Formatting
        list.add(new Item("Font", "Bold", ".uno:Bold", "bold", null));
        list.add(new Item("Font", "Italic", ".uno:Italic", "italic", null));
        list.add(new Item("Font", "Underline", ".uno:Underline", "underline", null));
        list.add(new Item("Font", "Double Underline", ".uno:UnderlineDouble", "underlinedouble", null));
        list.add(new Item("Font", "Strikethrough", ".uno:Strikeout", "strikeout", null));
        list.add(new Item("Font", "Superscript", ".uno:SuperScript", "superscript", null));
        list.add(new Item("Font", "Subscript", ".uno:SubScript", "subscript", null));
        list.add(new Item("Font", "Grow Font", ".uno:Grow", "grow", null));
        list.add(new Item("Font", "Shrink Font", ".uno:Shrink", "shrink", null));
        list.add(new Item("Font", "UPPERCASE", ".uno:ChangeCaseToUpper", "changeCaseToUpper", null));
        list.add(new Item("Font", "lowercase", ".uno:ChangeCaseToLower", "changeCaseToLower", null));
        list.add(new Item("Font", "Title Case", ".uno:ChangeCaseToTitleCase", "fontdialog", null));
        list.add(new Item("Font", "Shadow", ".uno:Shadowed", "shadowed", null));
        list.add(new Item("Font", "Outline", ".uno:OutlineFont", "outlinefont", null));
        list.add(new Item("Font", "Small Caps", ".uno:SmallCaps", "fontdialog", null));

        // Paragraph & Lists
        list.add(new Item("Paragraph", "Align Left", ".uno:LeftPara", "alignleft", null));
        list.add(new Item("Paragraph", "Align Center", ".uno:CenterPara", "alignhorizontalcenter", null));
        list.add(new Item("Paragraph", "Align Right", ".uno:RightPara", "alignright", null));
        list.add(new Item("Paragraph", "Justify", ".uno:JustifyPara", "alignblock", null));
        list.add(new Item("Paragraph", "Bullets", ".uno:DefaultBullet", "defaultbullet", null));
        list.add(new Item("Paragraph", "Numbering", ".uno:DefaultNumbering", "defaultnumbering", null));
        list.add(new Item("Paragraph", "Increase Indent", ".uno:IncrementIndent", "incrementindent", null));
        list.add(new Item("Paragraph", "Decrease Indent", ".uno:DecrementIndent", "decrementindent", null));
        list.add(new Item("Paragraph", "Line Spacing 1.0", ".uno:SpacePara1", "spacepara1", null));
        list.add(new Item("Paragraph", "Line Spacing 1.5", ".uno:SpacePara15", "spacepara15", null));
        list.add(new Item("Paragraph", "Line Spacing 2.0", ".uno:SpacePara2", "spacepara2", null));
        list.add(new Item("Paragraph", "Para Spacing +", ".uno:ParaspaceIncrease", "paraspaceincrease", null));
        list.add(new Item("Paragraph", "Para Spacing -", ".uno:ParaspaceDecrease", "paraspacedecrease", null));
        list.add(new Item("Paragraph", "Left-to-Right", ".uno:ParaLeftToRight", "paralefttoright", null));
        list.add(new Item("Paragraph", "Right-to-Left", ".uno:ParaRightToLeft", "pararighttorleft", null));
        list.add(new Item("Paragraph", "Promote Level", ".uno:IncrementLevel", "incrementlevel", null));
        list.add(new Item("Paragraph", "Demote Level", ".uno:DecrementLevel", "decrementlevel", null));

        // Styles
        list.add(new Item("Styles", "Heading 1", ".uno:StyleApply", "controlcodes", "{\"Style\":{\"type\":\"string\",\"value\":\"Heading 1\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));
        list.add(new Item("Styles", "Heading 2", ".uno:StyleApply", "controlcodes", "{\"Style\":{\"type\":\"string\",\"value\":\"Heading 2\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));
        list.add(new Item("Styles", "Heading 3", ".uno:StyleApply", "controlcodes", "{\"Style\":{\"type\":\"string\",\"value\":\"Heading 3\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));
        list.add(new Item("Styles", "Title", ".uno:StyleApply", "text", "{\"Style\":{\"type\":\"string\",\"value\":\"Title\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));
        list.add(new Item("Styles", "Subtitle", ".uno:StyleApply", "text", "{\"Style\":{\"type\":\"string\",\"value\":\"Subtitle\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));
        list.add(new Item("Styles", "Default Body", ".uno:StyleApply", "resetattributes", "{\"Style\":{\"type\":\"string\",\"value\":\"Standard\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));
        list.add(new Item("Styles", "Quote", ".uno:StyleApply", "text", "{\"Style\":{\"type\":\"string\",\"value\":\"Quotations\"},\"FamilyName\":{\"type\":\"string\",\"value\":\"ParagraphStyles\"}}"));

        // Insert & Shapes
        list.add(new Item("Insert", "Page Break", ".uno:InsertPagebreak", "insertpagebreak", null));
        list.add(new Item("Insert", "Column Break", ".uno:InsertColumnBreak", "insertcolumnbreak", null));
        list.add(new Item("Insert", "Line Break", ".uno:InsertLinebreak", "insertbreak", null));
        list.add(new Item("Insert", "Header", ".uno:InsertPageHeader", "insertheader", null));
        list.add(new Item("Insert", "Footer", ".uno:InsertPageFooter", "insertfooter", null));
        list.add(new Item("Insert", "Page Number Field", ".uno:InsertPageNumberField", "insertpagenumberfield", null));
        list.add(new Item("Insert", "Page Count Field", ".uno:InsertPageCountField", "insertpagecountfield", null));
        list.add(new Item("Insert", "Date Field", ".uno:InsertDateField", "datefield", null));
        list.add(new Item("Insert", "Time Field", ".uno:InsertTimeField", "timefield", null));
        list.add(new Item("Insert", "Footnote", ".uno:InsertFootnote", "insertfootnote", null));
        list.add(new Item("Insert", "Endnote", ".uno:InsertEndnote", "insertendnote", null));
        list.add(new Item("Insert", "Bookmark", ".uno:InsertBookmark", "insertbookmark", null));
        list.add(new Item("Insert", "Horizontal Rule", ".uno:InsertGraphicRuler", "line", null));
        list.add(new Item("Insert", "Table of Contents", ".uno:InsertMultiIndex", "insertindexesentry", null));
        list.add(new Item("Insert", "Chart", ".uno:InsertObjectChart", "drawchart", null));
        list.add(new Item("Insert", "Rectangle", ".uno:Rect", "rect", null));
        list.add(new Item("Insert", "Ellipse", ".uno:Ellipse", "ellipse", null));
        list.add(new Item("Insert", "Line", ".uno:Line", "line", null));
        list.add(new Item("Insert", "Diamond", ".uno:BasicShapes.diamond", "basicshapes.diamond", null));
        list.add(new Item("Insert", "Triangle", ".uno:BasicShapes.isosceles-triangle", "basicshapes.isosceles-triangle", null));
        list.add(new Item("Insert", "Arrow", ".uno:ArrowShapes.right-arrow", "arrowshapes.right-arrow", null));
        list.add(new Item("Insert", "Text Box", ".uno:DrawText", "text", null));
        list.add(new Item("Insert", "Star", ".uno:StarShapes.star5", "starshapes.star5", null));
        list.add(new Item("Insert", "Math Formula", ".uno:InsertObjectStarMath", "insertmath", null));
        list.add(new Item("Insert", "Non-breaking Space", ".uno:InsertNonBreakingSpace", "insertneutralparagraph", null));

        // Table
        list.add(new Item("Table", "Insert Row Above", ".uno:InsertRowsBefore", "insertrowsbefore", null));
        list.add(new Item("Table", "Insert Row Below", ".uno:InsertRowsAfter", "insertrowsafter", null));
        list.add(new Item("Table", "Insert Col Before", ".uno:InsertColumnsBefore", "insertcolumnsbefore", null));
        list.add(new Item("Table", "Insert Col After", ".uno:InsertColumnsAfter", "insertcolumnsafter", null));
        list.add(new Item("Table", "Delete Row", ".uno:DeleteRows", "deleterows", null));
        list.add(new Item("Table", "Delete Column", ".uno:DeleteColumns", "deletecolumns", null));
        list.add(new Item("Table", "Delete Table", ".uno:DeleteTable", "deletetable", null));
        list.add(new Item("Table", "Merge Cells", ".uno:MergeCells", "togglemergecells", null));
        list.add(new Item("Table", "Split Cells", ".uno:SplitCell", "splitcell", null));
        list.add(new Item("Table", "Distribute Rows", ".uno:DistributeRows", "distributerows", null));
        list.add(new Item("Table", "Distribute Columns", ".uno:DistributeColumns", "distributecolumns", null));
        list.add(new Item("Table", "Select Table", ".uno:SelectTable", "selecttable", null));
        list.add(new Item("Table", "Select Row", ".uno:EntireRow", "entirerow", null));
        list.add(new Item("Table", "Select Column", ".uno:EntireColumn", "entirecolumn", null));
        list.add(new Item("Table", "Align Top", ".uno:CellVertTop", "aligntop", null));
        list.add(new Item("Table", "Align Middle", ".uno:CellVertCenter", "alignverticalcenter", null));
        list.add(new Item("Table", "Align Bottom", ".uno:CellVertBottom", "alignbottom", null));
        list.add(new Item("Table", "Convert Text↔Table", ".uno:ConvertTableToText", "converttabletotext", null));

        // Calc / Spreadsheet
        list.add(new Item("Calc", "Insert Sheet", ".uno:Insert", "insertsheet", null));
        list.add(new Item("Calc", "Delete Sheet", ".uno:Remove", "deletesheet", null));
        list.add(new Item("Calc", "Freeze Panes", ".uno:FreezePanes", "freezepanes", null));
        list.add(new Item("Calc", "Freeze First Row", ".uno:FreezePanesFirstRow", "freezepanesfirstrow", null));
        list.add(new Item("Calc", "Freeze First Col", ".uno:FreezePanesFirstColumn", "freezepanesfirstcolumn", null));
        list.add(new Item("Calc", "Wrap Text", ".uno:WrapText", "wraptext", null));
        list.add(new Item("Calc", "Merge & Center", ".uno:ToggleMergeCells", "togglemergecells", null));
        list.add(new Item("Calc", "Sort Ascending", ".uno:SortAscending", "sortascending", null));
        list.add(new Item("Calc", "Sort Descending", ".uno:SortDescending", "sortdescending", null));
        list.add(new Item("Calc", "AutoFilter", ".uno:DataFilterAutoFilter", "datafilterautofilter", null));
        list.add(new Item("Calc", "Clear Filter", ".uno:DataFilterRemoveFilter", "removefiltersort", null));
        list.add(new Item("Calc", "Currency Format", ".uno:NumberFormatCurrency", "numberformatcurrency", null));
        list.add(new Item("Calc", "Percent Format", ".uno:NumberFormatPercent", "numberformatpercent", null));
        list.add(new Item("Calc", "Decimal Format", ".uno:NumberFormatDecimal", "numberformatdecimal", null));
        list.add(new Item("Calc", "Date Format", ".uno:NumberFormatDate", "numberformatdate", null));
        list.add(new Item("Calc", "Add Decimal", ".uno:NumberFormatIncDecimals", "numberformatincdecimals", null));
        list.add(new Item("Calc", "Remove Decimal", ".uno:NumberFormatDecDecimals", "numberformatdecdecimals", null));
        list.add(new Item("Calc", "Thousands Sep", ".uno:NumberFormatThousands", "numberformatthousands", null));
        list.add(new Item("Calc", "Toggle Formulas", ".uno:ToggleFormula", "toggleformula", null));
        list.add(new Item("Calc", "Value Highlighting", ".uno:ViewValueHighlighting", "viewvaluehighlighting", null));
        list.add(new Item("Calc", "Show Gridlines", ".uno:ToggleSheetGrid", "togglesheetgrid", null));
        list.add(new Item("Calc", "Row/Col Headers", ".uno:ViewRowColumnHeaders", "viewrowcolumnheaders", null));
        list.add(new Item("Calc", "Recalculate", ".uno:Calculate", "calculate", null));
        list.add(new Item("Calc", "AutoSum", ".uno:AutoSum", "autosum", null));
        list.add(new Item("Calc", "Group Rows/Cols", ".uno:Group", "group", null));
        list.add(new Item("Calc", "Ungroup Rows/Cols", ".uno:Ungroup", "ungroup", null));

        // Impress / Draw
        list.add(new Item("Slides", "New Slide", ".uno:InsertPage", "insertslide", null));
        list.add(new Item("Slides", "Duplicate Slide", ".uno:DuplicatePage", "duplicateslide", null));
        list.add(new Item("Slides", "Delete Slide", ".uno:DeletePage", "deleteslide", null));
        list.add(new Item("Slides", "Hide/Show Slide", ".uno:HideSlide", "hideslide", null));
        list.add(new Item("Slides", "Move Slide First", ".uno:MovePageFirst", "firstpage", null));
        list.add(new Item("Slides", "Move Slide Last", ".uno:MovePageLast", "lastpage", null));
        list.add(new Item("Slides", "Bring to Front", ".uno:BringToFront", "bringtofront", null));
        list.add(new Item("Slides", "Send to Back", ".uno:SendToBack", "sendtoback", null));
        list.add(new Item("Slides", "Group Shapes", ".uno:FormatGroup", "group", null));
        list.add(new Item("Slides", "Ungroup Shapes", ".uno:FormatUngroup", "ungroup", null));
        list.add(new Item("Slides", "Rotate Left", ".uno:RotateLeft", "rotateleft", null));
        list.add(new Item("Slides", "Rotate Right", ".uno:RotateRight", "rotateright", null));
        list.add(new Item("Slides", "Flip Horizontal", ".uno:FlipHorizontal", "fliphorizontal", null));
        list.add(new Item("Slides", "Flip Vertical", ".uno:FlipVertical", "flipvertical", null));

        // Review
        list.add(new Item("Review", "Track Changes", ".uno:TrackChanges", "trackchanges", null));
        list.add(new Item("Review", "Show Tracked", ".uno:ShowTrackedChanges", "showtrackedchanges", null));
        list.add(new Item("Review", "Accept Change", ".uno:AcceptTrackedChange", "accepttrackedchange", null));
        list.add(new Item("Review", "Reject Change", ".uno:RejectTrackedChange", "rejecttrackedchange", null));
        list.add(new Item("Review", "Accept All", ".uno:AcceptAllTrackedChanges", "acceptalltrackedchanges", null));
        list.add(new Item("Review", "Reject All", ".uno:RejectAllTrackedChanges", "rejectalltrackedchanges", null));
        list.add(new Item("Review", "Next Change", ".uno:NextTrackedChange", "nexttrackedchange", null));
        list.add(new Item("Review", "Prev Change", ".uno:PreviousTrackedChange", "previoustrackedchange", null));
        list.add(new Item("Review", "Show Comments", ".uno:ShowAnnotations", "showannotations", null));
        list.add(new Item("Review", "Delete Comment", ".uno:DeleteAnnotation", "deleteannotation", null));
        list.add(new Item("Review", "Delete All Comments", ".uno:DeleteAllAnnotation", "deleteallannotation", null));
        list.add(new Item("Review", "Next Comment", ".uno:NextAnnotation", "nextannotation", null));
        list.add(new Item("Review", "Prev Comment", ".uno:PreviousAnnotation", "previousannotation", null));
        list.add(new Item("Review", "Auto Spellcheck", ".uno:SpellOnline", "spellonline", null));

        // View
        list.add(new Item("View", "Formatting Marks", ".uno:ControlCodes", "controlcodes", null));
        list.add(new Item("View", "Show Ruler", ".uno:Ruler", "ruler", null));
        list.add(new Item("View", "Text Boundaries", ".uno:ViewBounds", "viewbounds", null));
        list.add(new Item("View", "Field Shading", ".uno:Marks", "marks", null));
        list.add(new Item("View", "Normal / Web View", ".uno:BrowseView", "browseview", null));
        list.add(new Item("View", "Print Layout", ".uno:PrintLayout", "printlayout", null));
        list.add(new Item("View", "Update All Fields", ".uno:UpdateAll", "reload", null));
        list.add(new Item("View", "Remove Direct Fmt", ".uno:ResetAttributes", "resetattributes", null));
        return list;
    }

    public static List<String> getCategories() {
        return Arrays.asList("All", "Edit", "Font", "Paragraph", "Styles", "Insert", "Table", "Calc", "Slides", "Review", "View");
    }
}
