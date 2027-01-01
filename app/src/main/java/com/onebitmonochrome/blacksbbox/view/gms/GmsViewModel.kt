package com.onebitmonochrome.blacksbbox.view.gms

import androidx.lifecycle.MutableLiveData
import com.onebitmonochrome.blacksbbox.bean.GmsBean
import com.onebitmonochrome.blacksbbox.bean.GmsInstallBean
import com.onebitmonochrome.blacksbbox.data.GmsRepository
import com.onebitmonochrome.blacksbbox.view.base.BaseViewModel


class GmsViewModel(private val mRepo: GmsRepository) : BaseViewModel() {

    val mInstalledLiveData = MutableLiveData<List<GmsBean>>()

    val mUpdateInstalledLiveData = MutableLiveData<GmsInstallBean>()
    val mMicroGProgress = MutableLiveData<GmsRepository.MicroGProgress?>()
    val mMicroGAppsState = MutableLiveData<GmsRepository.MicroGAppsState>()
    val mMicroGDownloadResult = MutableLiveData<String?>()

    fun getInstalledUser() {
        launchOnUI {
            mRepo.getGmsInstalledList(mInstalledLiveData)
        }
    }

    fun installGms(userID: Int) {
        launchOnUI {
            mRepo.installGms(userID,mUpdateInstalledLiveData)
        }
    }

    fun installMicroG(userID: Int) {
        launchOnUI {
            mRepo.installMicroG(userID, mUpdateInstalledLiveData) { mMicroGProgress.postValue(it) }
            mMicroGProgress.postValue(null)
            mMicroGAppsState.postValue(mRepo.microGAppsState())
        }
    }

    fun refreshMicroGApps() { launchOnUI { mMicroGAppsState.postValue(mRepo.microGAppsState()) } }

    fun downloadMicroGApps() {
        launchOnUI {
            try {
                val tag = mRepo.downloadMicroGApps { mMicroGProgress.postValue(it) }
                mMicroGDownloadResult.postValue("microG apps are downloaded ($tag)")
            } catch (t: Throwable) {
                mMicroGDownloadResult.postValue("microG download failed: ${t.message ?: t}")
            }
            mMicroGProgress.postValue(null)
            mMicroGAppsState.postValue(mRepo.microGAppsState())
        }
    }

    fun deleteMicroGApps() {
        launchOnUI {
            val ok = mRepo.deleteMicroGApps()
            mMicroGDownloadResult.postValue(
                if (ok) "Downloaded microG apps deleted" else "Could not delete microG apps")
            mMicroGAppsState.postValue(mRepo.microGAppsState())
        }
    }

    fun uninstallGms(userID: Int) {
        launchOnUI {
            mRepo.uninstallGms(userID,mUpdateInstalledLiveData)
        }
    }

    fun wipeGms(userID: Int) {
        launchOnUI {
            mRepo.wipeGms(userID, mUpdateInstalledLiveData)
        }
    }
}