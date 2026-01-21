package com.atguigu.tingshu.album.api;

import com.atguigu.tingshu.album.service.AlbumInfoService;
import com.atguigu.tingshu.common.cache.GuiGuCache;
import com.atguigu.tingshu.common.login.GuiGuLogin;
import com.atguigu.tingshu.common.result.Result;
import com.atguigu.tingshu.common.util.AuthContextHolder;
import com.atguigu.tingshu.model.album.AlbumInfo;
import com.atguigu.tingshu.query.album.AlbumInfoQuery;
import com.atguigu.tingshu.vo.album.AlbumInfoVo;
import com.atguigu.tingshu.vo.album.AlbumListVo;
import com.atguigu.tingshu.vo.album.AlbumStatVo;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.simpleframework.xml.core.Validate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "专辑管理")
@RestController
@RequestMapping("api/album")
@SuppressWarnings({"all"})
public class AlbumInfoApiController {

	@Autowired
	private AlbumInfoService albumInfoService;

	/**
	 * 保存专辑
	 * @param albumInfoVo
	 * @return
	 */
	@GuiGuLogin
	@Operation(summary = "保存专辑")
	@RequestMapping("/albumInfo/saveAlbumInfo")
	public Result saveAlbumInfo(@RequestBody @Validated AlbumInfoVo albumInfoVo) {
		albumInfoService.saveAlbumInfo(albumInfoVo);
		return Result.ok();
	}

	/**
	 * 查询当前用户专辑分页列表
	 * @param page 页码
	 * @param limit 页大小
	 * @param albumInfoQuery 查询条件对象
	 * @return
	 */
	@GuiGuLogin
	@Operation(summary = "查询当前用户专辑分页列表")
	@PostMapping("/albumInfo/findUserAlbumPage/{page}/{limit}")
	public Result<Page<AlbumListVo>> getUserAlbumPage(
			@PathVariable int page,
			@PathVariable int limit,
			@RequestBody AlbumInfoQuery albumInfoQuery){
		//1.获取登录用户ID
		Long userId = AuthContextHolder.getUserId();
		albumInfoQuery.setUserId(userId);
		//2.构建MP分页对象Page web层封装页码页大小
		Page<AlbumListVo> pageInfo = new Page<>(page, limit);
		//3.调用业务逻辑
		pageInfo = albumInfoService.getUserAlbumPage(pageInfo, albumInfoQuery);
		return Result.ok(pageInfo);
	}

	/**
	 * 根据专辑ID查询专辑信息（包含专辑标签及值）
	 * @param id 专辑ID(albumId)
	 * @return
	 */
	@GuiGuLogin(required = false)
	@GetMapping("/albumInfo/getAlbumInfo/{id}")
	@Operation(summary = "根据专辑ID查询专辑信息（包含专辑标签及值）")
	public Result<AlbumInfo> getAlbumInfo(@PathVariable Long id){
//		AlbumInfo albumInfo = albumInfoService.getAlbumInfo(id);
		AlbumInfo albumInfo = albumInfoService.getAlbumInfoFromDB(id);
		return Result.ok(albumInfo);
	}

	/**
	 * 根据专辑ID查询专辑信息（包含专辑标签及值）
	 * @param id
	 * @return
	 */
	@GuiGuCache(prefix = "album:info:")
	@GetMapping("/inner/albumInfo/getAlbumInfo/{id}")
	@Operation(summary = "根据专辑ID查询专辑信息（包含专辑标签及值）")
	public Result<AlbumInfo> getAlbumInfoInner(@PathVariable Long id){
		AlbumInfo albumInfo = albumInfoService.getAlbumInfo(id);
		return Result.ok(albumInfo);
	}

	/**
	 * 修改专辑信息
	 * @param id 专辑ID
	 * @param albumInfoVo 修改专辑信息VO对象
	 * @return
	 */
	@GuiGuLogin
	@Operation(summary = "修改专辑信息")
	@PutMapping("/albumInfo/updateAlbumInfo/{id}")
	public Result updateAlbumInfo(@PathVariable Long id, @RequestBody @Validated AlbumInfoVo albumInfoVo){
		albumInfoService.updateAlbumInfo(id, albumInfoVo);
		return Result.ok();
	}

	/**
	 * 根据专辑ID删除专辑
	 * @param id
	 * @return
	 */
	@GuiGuLogin
	@Operation(summary = "根据专辑ID删除专辑")
	@DeleteMapping("/albumInfo/removeAlbumInfo/{id}")
	public Result removeAlbumInfo(@PathVariable Long id){
		albumInfoService.removeAlbumInfo(id);
		return Result.ok();
	}

	/**
	 * 查询当前登录用户专辑列表
	 * @return
	 */
	@GuiGuLogin
	@Operation(summary = "查询当前登录用户专辑列表")
	@GetMapping("/albumInfo/findUserAllAlbumList")
	public Result<List<AlbumInfo>> getUserAllAlbumList(){
		//调用业务层获取用户专辑列表
		List<AlbumInfo> list = albumInfoService.getUserAllAlbumList();
		return Result.ok(list);
	}

	/**
	 * 根据专辑ID查询专辑统计信息
	 *
	 * @param albumId
	 * @return
	 */
	@GuiGuCache(prefix = "albumStatVo:")
	@Operation(summary = "根据专辑ID查询专辑统计信息")
	@GetMapping("/albumInfo/getAlbumStatVo/{albumId}")
	public Result<AlbumStatVo> getAlbumStatVo(@PathVariable Long albumId) {
		AlbumStatVo albumStatVo = albumInfoService.getAlbumStatVo(albumId);
		return Result.ok(albumStatVo);
	}
}

