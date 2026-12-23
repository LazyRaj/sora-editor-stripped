/*******************************************************************************
 *    sora-editor - the awesome code editor for Android
 *    https://github.com/Rosemoe/sora-editor
 *    Copyright (C) 2020-2024  Rosemoe
 *
 *     This library is free software; you can redistribute it and/or
 *     modify it under the terms of the GNU Lesser General Public
 *     License as published by the Free Software Foundation; either
 *     version 2.1 of the License, or (at your option) any later version.
 *
 *     Author: Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 ******************************************************************************/

package io.github.rosemoe.sora.editor.ts.binding

/**
 * Lightweight wrapper around a tree-sitter `TSNode`.
 *
 * Unlike `kotlin-tree-sitter`, stores the 4 context ints directly as primitive fields
 * instead of allocating a `jintArray` on every node marshaling.
 *
 * @author Raj Dave <154609380+LazyRaj@users.noreply.github.com>
 */
class TSNode(
    @JvmField internal val id: Long,
    @JvmField internal var ctx0: Int,
    @JvmField internal var ctx1: Int,
    @JvmField internal var ctx2: Int,
    @JvmField internal var ctx3: Int,
    @JvmField internal val tree: TSTree
) {
    val symbol: Int get() = nativeSymbol()
    val grammarSymbol: Int get() = nativeGrammarSymbol()
    val type: String get() = nativeType()
    val grammarType: String get() = nativeGrammarType()
    val language: TSLanguage get() = nativeLanguage()

    val isNull: Boolean get() = nativeIsNull()
    val isNamed: Boolean get() = nativeIsNamed()
    val isExtra: Boolean get() = nativeIsExtra()
    val isError: Boolean get() = nativeIsError()
    val isMissing: Boolean get() = nativeIsMissing()
    val hasError: Boolean get() = nativeHasError()
    val hasChanges: Boolean get() = nativeHasChanges()

    val parseState: Int get() = nativeParseState()
    val nextParseState: Int get() = nativeNextParseState()

    val startByte: Int get() = nativeStartByte()
    val endByte: Int get() = nativeEndByte()
    val startPoint: TSPoint get() = nativeStartPoint()
    val endPoint: TSPoint get() = nativeEndPoint()

    val range: TSRange get() = TSRange(startPoint, endPoint, startByte, endByte)

    val childCount: Int get() = nativeChildCount()
    val namedChildCount: Int get() = nativeNamedChildCount()
    val descendantCount: Int get() = nativeDescendantCount()

    val parent: TSNode? get() = nativeParent()
    val nextSibling: TSNode? get() = nativeNextSibling()
    val prevSibling: TSNode? get() = nativePrevSibling()
    val nextNamedSibling: TSNode? get() = nativeNextNamedSibling()
    val prevNamedSibling: TSNode? get() = nativePrevNamedSibling()
    val children: List<TSNode> get() = nativeChildren()

    fun getChild(index: Int): TSNode? = nativeChild(index)
    fun getNamedChild(index: Int): TSNode? = nativeNamedChild(index)
    fun firstChildForByte(byte: Int): TSNode? = nativeFirstChildForByte(byte)
    fun firstNamedChildForByte(byte: Int): TSNode? = nativeFirstNamedChildForByte(byte)
    fun childByFieldId(fieldId: Int): TSNode? = nativeChildByFieldId(fieldId)
    fun childByFieldName(name: String): TSNode? = nativeChildByFieldName(name)
    fun childrenByFieldId(fieldId: Int): List<TSNode> = nativeChildrenByFieldId(fieldId)
    fun fieldNameForChild(index: Int): String? = nativeFieldNameForChild(index)
    fun fieldNameForNamedChild(index: Int): String? = nativeFieldNameForNamedChild(index)
    fun childWithDescendant(descendant: TSNode): TSNode? = nativeChildWithDescendant(descendant)

    fun descendantForByteRange(startByte: Int, endByte: Int): TSNode? =
        nativeDescendantForByteRange(startByte, endByte)

    fun descendantForPointRange(startPoint: TSPoint, endPoint: TSPoint): TSNode? =
        nativeDescendantForPointRange(startPoint.row, startPoint.column, endPoint.row, endPoint.column)

    fun namedDescendantForByteRange(startByte: Int, endByte: Int): TSNode? =
        nativeNamedDescendantForByteRange(startByte, endByte)

    fun namedDescendantForPointRange(startPoint: TSPoint, endPoint: TSPoint): TSNode? =
        nativeNamedDescendantForPointRange(startPoint.row, startPoint.column, endPoint.row, endPoint.column)

    fun edit(edit: TSInputEdit) = nativeEdit(edit)
    fun toSexp(): String = nativeSexp()
    fun walk(): TSTreeCursor = TSTreeCursor(this)

    override fun equals(other: Any?): Boolean = other is TSNode && nativeEquals(other)

    override fun hashCode(): Int {
        var h = id.hashCode()
        h = 31 * h + tree.nativePtr.hashCode()
        return h
    }

    override fun toString(): String = toSexp()

    private external fun nativeSymbol(): Int
    private external fun nativeGrammarSymbol(): Int
    private external fun nativeType(): String
    private external fun nativeGrammarType(): String
    private external fun nativeLanguage(): TSLanguage
    private external fun nativeIsNull(): Boolean
    private external fun nativeIsNamed(): Boolean
    private external fun nativeIsExtra(): Boolean
    private external fun nativeIsError(): Boolean
    private external fun nativeIsMissing(): Boolean
    private external fun nativeHasError(): Boolean
    private external fun nativeHasChanges(): Boolean
    private external fun nativeParseState(): Int
    private external fun nativeNextParseState(): Int
    private external fun nativeStartByte(): Int
    private external fun nativeEndByte(): Int
    private external fun nativeStartPoint(): TSPoint
    private external fun nativeEndPoint(): TSPoint
    private external fun nativeChildCount(): Int
    private external fun nativeNamedChildCount(): Int
    private external fun nativeDescendantCount(): Int
    private external fun nativeParent(): TSNode?
    private external fun nativeNextSibling(): TSNode?
    private external fun nativePrevSibling(): TSNode?
    private external fun nativeNextNamedSibling(): TSNode?
    private external fun nativePrevNamedSibling(): TSNode?
    private external fun nativeChild(index: Int): TSNode?
    private external fun nativeNamedChild(index: Int): TSNode?
    private external fun nativeChildren(): List<TSNode>
    private external fun nativeFirstChildForByte(byte: Int): TSNode?
    private external fun nativeFirstNamedChildForByte(byte: Int): TSNode?
    private external fun nativeChildByFieldId(id: Int): TSNode?
    private external fun nativeChildByFieldName(name: String): TSNode?
    private external fun nativeChildrenByFieldId(id: Int): List<TSNode>
    private external fun nativeFieldNameForChild(index: Int): String?
    private external fun nativeFieldNameForNamedChild(index: Int): String?
    private external fun nativeChildWithDescendant(descendant: TSNode): TSNode?
    private external fun nativeDescendantForByteRange(start: Int, end: Int): TSNode?
    private external fun nativeDescendantForPointRange(sr: Int, sc: Int, er: Int, ec: Int): TSNode?
    private external fun nativeNamedDescendantForByteRange(start: Int, end: Int): TSNode?
    private external fun nativeNamedDescendantForPointRange(sr: Int, sc: Int, er: Int, ec: Int): TSNode?
    private external fun nativeEdit(edit: TSInputEdit)
    private external fun nativeSexp(): String
    private external fun nativeEquals(other: TSNode): Boolean
}
